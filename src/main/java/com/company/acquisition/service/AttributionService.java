package com.company.acquisition.service;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

public final class AttributionService {

    private AttributionService() {
    }

    public record AttributionBridgeResult(
            String userId,
            String applicationId,
            String loanId,
            Map<String, String> platformAttribution,
            Map<String, String> internalAttribution,
            OffsetDateTime resolvedAt
    ) {
    }

    public static AttributionBridgeResult buildAttributionBridge(
            Map<String, String> touchpoint,
            Map<String, String> funnelEvent
    ) {
        String userId = value(funnelEvent, "user_id");
        String applicationId = value(funnelEvent, "application_id");
        String loanId = value(funnelEvent, "loan_id");

        Map<String, String> platformAttribution = new LinkedHashMap<>();
        platformAttribution.put("channel", value(touchpoint, "channel"));
        platformAttribution.put("campaign_id", value(touchpoint, "campaign_id"));
        platformAttribution.put("ad_group_id", value(touchpoint, "ad_group_id"));
        platformAttribution.put("keyword_id", value(touchpoint, "keyword_id"));

        Map<String, String> internalAttribution = new LinkedHashMap<>();
        internalAttribution.put("channel", value(touchpoint, "channel"));
        internalAttribution.put("campaign_id", value(touchpoint, "campaign_id"));
        internalAttribution.put("ad_group_id", value(touchpoint, "ad_group_id"));
        internalAttribution.put("keyword_id", value(touchpoint, "keyword_id"));
        putIfPresent(internalAttribution, "application_id", applicationId);
        putIfPresent(internalAttribution, "loan_id", loanId);

        return new AttributionBridgeResult(
                userId,
                applicationId,
                loanId,
                Map.copyOf(platformAttribution),
                Map.copyOf(internalAttribution),
                OffsetDateTime.now()
        );
    }

    private static String value(Map<String, String> data, String key) {
        String value = data.get(key);
        return value == null ? "" : value;
    }

    private static void putIfPresent(Map<String, String> target, String key, String value) {
        if (!value.isEmpty()) {
            target.put(key, value);
        }
    }
}
