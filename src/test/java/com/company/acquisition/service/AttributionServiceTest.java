package com.company.acquisition.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class AttributionServiceTest {

    @Test
    void buildAttributionBridgeKeepsPlatformAndInternalViews() {
        Map<String, String> touchpoint = Map.of(
                "channel", "google",
                "campaign_id", "campaign-1",
                "ad_group_id", "ad-group-1",
                "keyword_id", "keyword-1",
                "keyword_text_snapshot", "loan app"
        );
        Map<String, String> funnelEvent = Map.of(
                "user_id", "user-1",
                "application_id", "application-1",
                "loan_id", "loan-1"
        );

        AttributionService.AttributionBridgeResult bridge =
                AttributionService.buildAttributionBridge(touchpoint, funnelEvent);

        assertThat(bridge.platformAttribution().get("campaign_id")).isEqualTo("campaign-1");
        assertThat(bridge.internalAttribution().get("channel")).isEqualTo("google");
        assertThat(bridge.internalAttribution().get("campaign_id")).isEqualTo("campaign-1");
        assertThat(bridge.internalAttribution().get("application_id")).isEqualTo("application-1");
    }

    @Test
    void buildAttributionBridgePreservesLoanLinkForFundingEvent() {
        Map<String, String> touchpoint = Map.of(
                "channel", "apple_search_ads",
                "campaign_id", "campaign-2",
                "ad_group_id", "ad-group-2",
                "keyword_id", "keyword-2"
        );
        Map<String, String> funnelEvent = Map.of(
                "user_id", "user-2",
                "application_id", "app-2",
                "loan_id", "loan-2"
        );

        AttributionService.AttributionBridgeResult bridge =
                AttributionService.buildAttributionBridge(touchpoint, funnelEvent);

        assertThat(bridge.loanId()).isEqualTo("loan-2");
        assertThat(bridge.internalAttribution().get("loan_id")).isEqualTo("loan-2");
    }

    @Test
    void buildAttributionBridgeKeepsLoanLinkWhenLateStageEventOnlyHasLoanId() {
        Map<String, String> touchpoint = Map.of(
                "channel", "google",
                "campaign_id", "campaign-3",
                "ad_group_id", "ad-group-3",
                "keyword_id", "keyword-3"
        );
        Map<String, String> funnelEvent = Map.of(
                "user_id", "user-3",
                "loan_id", "loan-3"
        );

        AttributionService.AttributionBridgeResult bridge =
                AttributionService.buildAttributionBridge(touchpoint, funnelEvent);

        assertThat(bridge.applicationId()).isEmpty();
        assertThat(bridge.loanId()).isEqualTo("loan-3");
        assertThat(bridge.internalAttribution()).doesNotContainKey("application_id");
        assertThat(bridge.internalAttribution().get("loan_id")).isEqualTo("loan-3");
    }
}
