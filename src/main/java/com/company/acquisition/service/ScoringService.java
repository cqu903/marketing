package com.company.acquisition.service;

import java.util.Map;

public final class ScoringService {

    public record ScoreResult(double quality_score, double opportunity_score, double final_score, boolean eligible) {
    }

    private static final Map<String, Double> STAGE_WEIGHTS = Map.of(
            "registration", 0.15,
            "application", 0.30,
            "approval", 0.20,
            "funding", 0.35
    );

    private ScoringService() {
    }

    public static ScoreResult scoreKeywordOpportunity(
            Map<String, Double> quality,
            Map<String, Double> opportunity,
            Map<String, Double> constraints
    ) {
        double qualityScore = STAGE_WEIGHTS.entrySet().stream()
                .mapToDouble(entry -> quality.getOrDefault(entry.getKey(), 0.0) * entry.getValue())
                .sum();

        double opportunityScore = (
                opportunity.getOrDefault("trend", 0.0)
                        + opportunity.getOrDefault("competition", 0.0)
        ) / 2.0;

        boolean eligible = constraints.getOrDefault("predicted_cpa", Double.MAX_VALUE)
                <= constraints.getOrDefault("cpa_ceiling", 0.0)
                && constraints.getOrDefault("daily_budget_spent", 0.0)
                <= constraints.getOrDefault("daily_budget_cap", Double.MAX_VALUE)
                && constraints.getOrDefault("monthly_budget_spent", 0.0)
                <= constraints.getOrDefault("monthly_budget_cap", Double.MAX_VALUE)
                && constraints.getOrDefault("keyword_status_negative_candidate", 0.0) <= 0.0
                && constraints.getOrDefault("keyword_active", 1.0) > 0.0
                && constraints.getOrDefault("channel_overheated", 0.0) <= 0.0
                && !(
                        constraints.getOrDefault("keyword_class_competitor", 0.0) > 0.0
                                && constraints.getOrDefault("competitor_enabled", 1.0) <= 0.0
                );

        double finalScore = eligible ? qualityScore * opportunityScore : 0.0;

        return new ScoreResult(qualityScore, opportunityScore, finalScore, eligible);
    }
}
