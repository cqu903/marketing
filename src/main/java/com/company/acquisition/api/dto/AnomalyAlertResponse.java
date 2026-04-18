package com.company.acquisition.api.dto;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

public record AnomalyAlertResponse(
        List<Item> items
) {

    public record Item(
            Long id,
            String alertType,
            String severity,
            String status,
            String channel,
            String keywordId,
            String summary,
            Map<String, Object> details,
            OffsetDateTime detectedAt
    ) {
    }
}
