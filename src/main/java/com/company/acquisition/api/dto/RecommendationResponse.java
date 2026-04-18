package com.company.acquisition.api.dto;

import java.time.LocalDate;
import java.util.List;

public record RecommendationResponse(List<Item> items) {

    public record Item(
            String recommendationId,
            LocalDate recommendationDate,
            String status,
            double confidenceScore,
            String channel,
            String keyword,
            String actionType,
            List<String> reasonCodes,
            String riskNote
    ) {
    }
}
