package com.company.acquisition.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.Map;
import org.junit.jupiter.api.Test;

class ScoringServiceTest {

    @Test
    void scoreKeywordOpportunityCombinesQualityAndConstraints() {
        var result = ScoringService.scoreKeywordOpportunity(
                Map.of("registration", 0.6, "application", 0.5, "approval", 0.4, "funding", 0.3),
                Map.of("trend", 0.8, "competition", 0.6),
                Map.of("predicted_cpa", 3200.0, "cpa_ceiling", 4000.0)
        );

        assertThat(result.eligible()).isTrue();
        assertThat(result.quality_score()).isCloseTo(0.425, within(0.0000001));
        assertThat(result.opportunity_score()).isCloseTo(0.7, within(0.0000001));
        assertThat(result.final_score()).isCloseTo(0.2975, within(0.0000001));
    }

    @Test
    void scoreKeywordOpportunityBlocksWhenCpaExceedsCeiling() {
        var result = ScoringService.scoreKeywordOpportunity(
                Map.of("registration", 0.8, "application", 0.7, "approval", 0.6, "funding", 0.5),
                Map.of("trend", 0.9, "competition", 0.7),
                Map.of("predicted_cpa", 4200.0, "cpa_ceiling", 4000.0)
        );

        assertThat(result.eligible()).isFalse();
        assertThat(result.final_score()).isCloseTo(0.0, within(0.0000001));
    }

    @Test
    void scoreKeywordOpportunityBlocksWhenDailyBudgetAlreadyExceeded() {
        var result = ScoringService.scoreKeywordOpportunity(
                Map.of("registration", 0.8, "application", 0.7, "approval", 0.6, "funding", 0.5),
                Map.of("trend", 0.9, "competition", 0.7),
                Map.of(
                        "predicted_cpa", 3200.0,
                        "cpa_ceiling", 4000.0,
                        "daily_budget_spent", 10500.0,
                        "daily_budget_cap", 10000.0
                )
        );

        assertThat(result.eligible()).isFalse();
        assertThat(result.final_score()).isCloseTo(0.0, within(0.0000001));
    }

    @Test
    void scoreKeywordOpportunityBlocksCompetitorKeywordsWhenGuardDisabled() {
        var result = ScoringService.scoreKeywordOpportunity(
                Map.of("registration", 0.8, "application", 0.7, "approval", 0.6, "funding", 0.5),
                Map.of("trend", 0.9, "competition", 0.7),
                Map.of(
                        "predicted_cpa", 3200.0,
                        "cpa_ceiling", 4000.0,
                        "keyword_class_competitor", 1.0,
                        "competitor_enabled", 0.0
                )
        );

        assertThat(result.eligible()).isFalse();
        assertThat(result.final_score()).isCloseTo(0.0, within(0.0000001));
    }
}
