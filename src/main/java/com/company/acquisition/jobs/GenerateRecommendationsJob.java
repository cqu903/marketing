package com.company.acquisition.jobs;

import com.company.acquisition.domain.recommendations.Recommendation;
import com.company.acquisition.repository.RecommendationRepository;
import com.company.acquisition.service.RecommendationService;
import com.company.acquisition.service.ScoringService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class GenerateRecommendationsJob {

    private static volatile List<RecommendationService.RecommendationResult> latestRecommendations = List.of();
    private final RecommendationRepository recommendationRepository;
    private final ObjectMapper objectMapper;

    public GenerateRecommendationsJob(
            RecommendationRepository recommendationRepository,
            ObjectMapper objectMapper
    ) {
        this.recommendationRepository = recommendationRepository;
        this.objectMapper = objectMapper;
    }

    @Scheduled(cron = "${acquisition.recommendations.cron:0 0 8 * * *}")
    public void generateDaily() {
        latestRecommendations = List.of(
                RecommendationService.generateRecommendation(
                        "google",
                        "loan app",
                        new ScoringService.ScoreResult(0.7, 0.6, 0.42, true),
                        Map.of("trend_direction", "rising", "competition_pressure", "medium")
                )
        );
        recommendationRepository.saveAll(latestRecommendations.stream().map(this::toEntity).toList());
    }

    public static List<RecommendationService.RecommendationResult> latestRecommendations() {
        return latestRecommendations;
    }

    private Recommendation toEntity(RecommendationService.RecommendationResult recommendationResult) {
        Recommendation recommendation = new Recommendation();
        recommendation.setExternalRecommendationId(recommendationResult.recommendationId());
        recommendation.setRecommendationDate(recommendationResult.recommendationDate());
        recommendation.setChannel(recommendationResult.channel());
        recommendation.setKeywordId(null);
        recommendation.setActionType(recommendationResult.actionType());
        recommendation.setReasonCodesJson(writeJson(recommendationResult.reasonCodes()));
        recommendation.setRecommendationPayloadJson(writeJson(Map.of(
                "keyword", recommendationResult.keyword(),
                "recommended_range", recommendationResult.recommendedRange(),
                "evidence_snapshot", recommendationResult.evidenceSnapshot(),
                "risk_note", recommendationResult.riskNote()
        )));
        recommendation.setConfidenceScore(BigDecimal.valueOf(recommendationResult.confidenceScore()));
        recommendation.setStatus(recommendationResult.status());
        return recommendation;
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to serialize recommendation payload", exception);
        }
    }
}
