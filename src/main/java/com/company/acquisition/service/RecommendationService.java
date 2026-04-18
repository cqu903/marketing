package com.company.acquisition.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class RecommendationService {

    public record RecommendationResult(
            String recommendationId,
            LocalDate recommendationDate,
            String status,
            double confidenceScore,
            String channel,
            String keyword,
            String actionType,
            Map<String, Object> recommendedRange,
            List<String> reasonCodes,
            Map<String, Object> evidenceSnapshot,
            String riskNote
    ) {
    }

    private RecommendationService() {
    }

    public static RecommendationResult generateRecommendation(
            String channel,
            String keyword,
            ScoringService.ScoreResult score,
            Map<String, Object> signals
    ) {
        String actionType = score.eligible() && score.final_score() >= 0.40 ? "raise_bid" : "watch";

        Map<String, Object> recommendedRange = actionType.equals("raise_bid")
                ? Map.of("min", 1.05, "max", 1.15, "unit", "multiplier")
                : Map.of("min", 1.00, "max", 1.00, "unit", "multiplier");

        List<String> reasonCodes = "rising".equals(signals.get("trend_direction"))
                ? List.of("trend_rising")
                : List.of("trend_flat");

        return new RecommendationResult(
                UUID.randomUUID().toString(),
                LocalDate.now(),
                "generated",
                score.final_score(),
                channel,
                keyword,
                actionType,
                recommendedRange,
                reasonCodes,
                signals,
                "watch_cpa_drift"
        );
    }
}
