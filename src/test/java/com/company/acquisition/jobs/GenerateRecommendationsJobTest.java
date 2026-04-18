package com.company.acquisition.jobs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.company.acquisition.domain.recommendations.Recommendation;
import com.company.acquisition.repository.RecommendationRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

class GenerateRecommendationsJobTest {

    @Test
    void generateDailyPersistsGeneratedRecommendations() {
        RecommendationRepository recommendationRepository = Mockito.mock(RecommendationRepository.class);
        when(recommendationRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        GenerateRecommendationsJob job = new GenerateRecommendationsJob(recommendationRepository, new ObjectMapper());

        job.generateDaily();

        ArgumentCaptor<List<Recommendation>> saved = ArgumentCaptor.forClass(List.class);
        verify(recommendationRepository).saveAll(saved.capture());

        assertThat(saved.getValue()).hasSize(1);
        Recommendation recommendation = saved.getValue().getFirst();
        assertThat(recommendation.getExternalRecommendationId()).isNotBlank();
        assertThat(recommendation.getActionType()).isEqualTo("raise_bid");
        assertThat(recommendation.getStatus()).isEqualTo("generated");
        assertThat(recommendation.getReasonCodesJson()).contains("trend_rising");
    }
}
