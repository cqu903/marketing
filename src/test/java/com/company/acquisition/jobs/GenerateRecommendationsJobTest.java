package com.company.acquisition.jobs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.company.acquisition.domain.recommendations.Recommendation;
import com.company.acquisition.domain.signals.KeywordMaster;
import com.company.acquisition.domain.signals.MarketSignal;
import com.company.acquisition.repository.KeywordMasterRepository;
import com.company.acquisition.repository.MarketSignalRepository;
import com.company.acquisition.repository.RecommendationRepository;
import com.company.acquisition.service.RecommendationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

class GenerateRecommendationsJobTest {

    @Test
    void generateDailyPersistsGeneratedRecommendations() {
        RecommendationRepository recommendationRepository = Mockito.mock(RecommendationRepository.class);
        MarketSignalRepository marketSignalRepository = Mockito.mock(MarketSignalRepository.class);
        KeywordMasterRepository keywordMasterRepository = Mockito.mock(KeywordMasterRepository.class);
        when(recommendationRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        when(marketSignalRepository.findAll()).thenReturn(List.of(risingMarketSignal()));
        when(keywordMasterRepository.findByKeywordId("loan app"))
                .thenReturn(java.util.Optional.of(keywordMaster()));

        GenerateRecommendationsJob job = new GenerateRecommendationsJob(
                recommendationRepository,
                new RecommendationService(marketSignalRepository, keywordMasterRepository, new ObjectMapper())
        );

        job.generateDaily();

        ArgumentCaptor<List<Recommendation>> saved = ArgumentCaptor.forClass(List.class);
        verify(recommendationRepository).saveAll(saved.capture());

        assertThat(saved.getValue()).hasSize(1);
        Recommendation recommendation = saved.getValue().getFirst();
        assertThat(recommendation.getExternalRecommendationId()).isNotBlank();
        assertThat(recommendation.getKeywordId()).isEqualTo("loan app");
        assertThat(recommendation.getActionType()).isEqualTo("raise_bid");
        assertThat(recommendation.getStatus()).isEqualTo("generated");
        assertThat(recommendation.getReasonCodesJson()).contains("trend_rising");
    }

    @Test
    void generateDailySkipsRecommendationsAlreadyPersistedForSameExternalId() {
        RecommendationRepository recommendationRepository = Mockito.mock(RecommendationRepository.class);
        MarketSignalRepository marketSignalRepository = Mockito.mock(MarketSignalRepository.class);
        KeywordMasterRepository keywordMasterRepository = Mockito.mock(KeywordMasterRepository.class);
        Map<String, Recommendation> persistedByExternalId = new HashMap<>();

        when(marketSignalRepository.findAll()).thenReturn(List.of(risingMarketSignal()));
        when(keywordMasterRepository.findByKeywordId("loan app"))
                .thenReturn(java.util.Optional.of(keywordMaster()));
        when(recommendationRepository.findByExternalRecommendationId(anyString()))
                .thenAnswer(invocation -> java.util.Optional.ofNullable(
                        persistedByExternalId.get(invocation.getArgument(0, String.class))
                ));
        when(recommendationRepository.saveAll(anyList())).thenAnswer(invocation -> {
            List<Recommendation> saved = invocation.getArgument(0);
            saved.forEach(recommendation -> persistedByExternalId.put(recommendation.getExternalRecommendationId(), recommendation));
            return saved;
        });

        GenerateRecommendationsJob job = new GenerateRecommendationsJob(
                recommendationRepository,
                new RecommendationService(marketSignalRepository, keywordMasterRepository, new ObjectMapper())
        );

        job.generateDaily();
        job.generateDaily();

        ArgumentCaptor<List<Recommendation>> saved = ArgumentCaptor.forClass(List.class);
        verify(recommendationRepository).saveAll(saved.capture());
        assertThat(saved.getValue()).hasSize(1);
        assertThat(persistedByExternalId).hasSize(1);
    }

    private static MarketSignal risingMarketSignal() {
        MarketSignal signal = new MarketSignal();
        signal.setSignalDate(LocalDate.of(2026, 4, 18));
        signal.setChannel("google");
        signal.setKeywordId("loan app");
        signal.setSpend(BigDecimal.valueOf(2500));
        signal.setImpressions(120);
        signal.setClicks(60);
        signal.setMetricsJson("{\"trend_direction\":\"rising\",\"attributed_funding_count\":2}");
        return signal;
    }

    private static KeywordMaster keywordMaster() {
        KeywordMaster keywordMaster = new KeywordMaster();
        keywordMaster.setKeywordId("loan app");
        keywordMaster.setKeywordText("loan app");
        keywordMaster.setChannel("google");
        keywordMaster.setIntentCategory("generic");
        keywordMaster.setActive(true);
        return keywordMaster;
    }
}
