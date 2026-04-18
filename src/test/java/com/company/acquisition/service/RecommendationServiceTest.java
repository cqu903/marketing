package com.company.acquisition.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

import com.company.acquisition.domain.signals.MarketSignal;
import com.company.acquisition.jobs.BuildSignalsJob;
import com.company.acquisition.jobs.GenerateRecommendationsJob;
import com.company.acquisition.repository.MarketSignalRepository;
import com.company.acquisition.repository.RecommendationRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class RecommendationServiceTest {

    @Test
    void generateRecommendationRaiseBidIncludesExplanationAndStableMetadata() {
        var recommendation = RecommendationService.generateRecommendation(
                "google",
                "loan app",
                new ScoringService.ScoreResult(0.7, 0.6, 0.42, true),
                Map.of("trend_direction", "rising", "competition_pressure", "medium")
        );

        assertThat(recommendation.recommendationId()).isNotBlank();
        assertThat(recommendation.recommendationDate()).isEqualTo(LocalDate.now());
        assertThat(recommendation.status()).isEqualTo("generated");
        assertThat(recommendation.confidenceScore()).isEqualTo(0.42);

        assertThat(recommendation.channel()).isEqualTo("google");
        assertThat(recommendation.keyword()).isEqualTo("loan app");
        assertThat(recommendation.actionType()).isEqualTo("raise_bid");
        assertThat(recommendation.recommendedRange())
                .containsOnlyKeys("min", "max", "unit")
                .containsEntry("unit", "multiplier")
                .containsEntry("min", 1.05)
                .containsEntry("max", 1.15);
        assertThat(recommendation.reasonCodes()).containsExactly("trend_rising");
        assertThat(recommendation.evidenceSnapshot()).containsEntry("trend_direction", "rising");
        assertThat(recommendation.riskNote()).isEqualTo("watch_cpa_drift");
    }

    @Test
    void generateRecommendationWatchBranchUsesFlatReasonAndNeutralRange() {
        var recommendation = RecommendationService.generateRecommendation(
                "meta",
                "instant loan",
                new ScoringService.ScoreResult(0.7, 0.6, 0.39, true),
                Map.of("trend_direction", "flat", "competition_pressure", "high")
        );

        assertThat(recommendation.actionType()).isEqualTo("watch");
        assertThat(recommendation.reasonCodes()).containsExactly("trend_flat");
        assertThat(recommendation.recommendedRange())
                .containsOnlyKeys("min", "max", "unit")
                .containsEntry("unit", "multiplier")
                .containsEntry("min", 1.00)
                .containsEntry("max", 1.00);
        assertThat(recommendation.status()).isEqualTo("generated");
        assertThat(recommendation.confidenceScore()).isEqualTo(0.39);
    }

    @Test
    void buildSignalsJobExposesLatestSignalSnapshot() {
        MarketSignalRepository marketSignalRepository = Mockito.mock(MarketSignalRepository.class);
        when(marketSignalRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        BuildSignalsJob job = new BuildSignalsJob(marketSignalRepository, new ObjectMapper());

        job.buildSignals();

        Map<String, Object> latestSnapshot = BuildSignalsJob.latestSignalSnapshot();
        assertThat(latestSnapshot).containsKeys("keyword_trend_signal", "competitor_signal");
    }

    @Test
    void generateRecommendationsJobExposesLatestRecommendations() {
        RecommendationRepository recommendationRepository = Mockito.mock(RecommendationRepository.class);
        when(recommendationRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        GenerateRecommendationsJob job = new GenerateRecommendationsJob(recommendationRepository, new ObjectMapper());

        job.generateDaily();

        List<RecommendationService.RecommendationResult> latest = GenerateRecommendationsJob.latestRecommendations();
        assertThat(latest).hasSize(1);
        assertThat(latest.getFirst().recommendationId()).isNotBlank();
        assertThat(latest.getFirst().status()).isEqualTo("generated");
    }

    @Test
    void buildSignalsJobPersistsSignalsToMarketSignalsRepository() {
        MarketSignalRepository marketSignalRepository = Mockito.mock(MarketSignalRepository.class);
        when(marketSignalRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        BuildSignalsJob job = new BuildSignalsJob(marketSignalRepository, new ObjectMapper());

        job.buildSignals();

        @SuppressWarnings("unchecked")
        var captor = org.mockito.ArgumentCaptor.forClass(List.class);
        org.mockito.Mockito.verify(marketSignalRepository).saveAll(captor.capture());

        List<MarketSignal> saved = captor.getValue();
        assertThat(saved).hasSize(2);
        assertThat(saved).extracting(MarketSignal::getChannel)
                .containsExactlyInAnyOrder("keyword_trend_signal", "competitor_signal");
        assertThat(saved).allSatisfy(signal -> {
            assertThat(signal.getMetricsJson()).isNotBlank();
            assertThat(signal.getSignalDate()).isEqualTo(LocalDate.now());
        });
    }
}
