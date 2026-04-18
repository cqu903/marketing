package com.company.acquisition.jobs;

import com.company.acquisition.domain.recommendations.Recommendation;
import com.company.acquisition.repository.RecommendationRepository;
import com.company.acquisition.service.JobRunService;
import com.company.acquisition.service.RecommendationService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class GenerateRecommendationsJob {

    private static volatile List<RecommendationService.RecommendationResult> latestRecommendations = List.of();
    private final RecommendationRepository recommendationRepository;
    private final RecommendationService recommendationService;
    private final JobRunService jobRunService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    public GenerateRecommendationsJob(
            RecommendationRepository recommendationRepository,
            RecommendationService recommendationService,
            JobRunService jobRunService
    ) {
        this.recommendationRepository = recommendationRepository;
        this.recommendationService = recommendationService;
        this.jobRunService = jobRunService;
    }

    public GenerateRecommendationsJob(
            RecommendationRepository recommendationRepository,
            RecommendationService recommendationService
    ) {
        this(recommendationRepository, recommendationService, null);
    }

    @Scheduled(cron = "${acquisition.recommendations.cron:0 0 8 * * *}")
    public void generateDaily() {
        latestRecommendations = recommendationService.generateDailyRecommendations();
        if (!latestRecommendations.isEmpty()) {
            List<Recommendation> newRecommendations = latestRecommendations.stream()
                    .map(this::toEntity)
                    .filter(recommendation -> recommendationRepository.findByExternalRecommendationId(
                            recommendation.getExternalRecommendationId()
                    ).isEmpty())
                    .toList();
            if (!newRecommendations.isEmpty()) {
                recommendationRepository.saveAll(newRecommendations);
            }
        }
        if (jobRunService != null) {
            jobRunService.recordSuccess("generate-recommendations", latestRecommendations.size(), Map.of());
        }
    }

    public static List<RecommendationService.RecommendationResult> latestRecommendations() {
        return latestRecommendations;
    }

    private Recommendation toEntity(RecommendationService.RecommendationResult recommendationResult) {
        Recommendation recommendation = new Recommendation();
        recommendation.setExternalRecommendationId(recommendationResult.recommendationId());
        recommendation.setRecommendationDate(recommendationResult.recommendationDate());
        recommendation.setChannel(recommendationResult.channel());
        recommendation.setKeywordId(recommendationResult.keyword());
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
