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
                "keyword_text_snapshot", "loan app",
                "click_identifier", "gclid-1",
                "creative_id", "creative-1",
                "application_id", "application-1"
        );
        Map<String, String> funnelEvent = Map.of(
                "user_id", "user-1",
                "application_id", "application-1",
                "loan_id", "loan-1",
                "event_type", "funding_disbursed",
                "event_time", "2026-04-18T10:00:00Z",
                "click_identifier", "gclid-1"
        );

        AttributionService.AttributionBridgeResult bridge =
                AttributionService.buildAttributionBridge(touchpoint, funnelEvent);

        assertThat(bridge.platformAttribution().get("campaign_id")).isEqualTo("campaign-1");
        assertThat(bridge.platformAttribution().get("truth_type")).isEqualTo("platform_truth");
        assertThat(bridge.platformAttribution().get("click_identifier")).isEqualTo("gclid-1");
        assertThat(bridge.platformAttribution()).doesNotContainKey("application_id");
        assertThat(bridge.internalAttribution().get("truth_type")).isEqualTo("business_truth");
        assertThat(bridge.internalAttribution().get("channel")).isEqualTo("google");
        assertThat(bridge.internalAttribution().get("application_id")).isEqualTo("application-1");
        assertThat(bridge.internalAttribution().get("loan_id")).isEqualTo("loan-1");
        assertThat(bridge.internalAttribution().get("event_type")).isEqualTo("funding_disbursed");
        assertThat(bridge.internalAttribution().get("conflict_label")).isEqualTo("platform_strong_business_strong");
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
                "keyword_id", "keyword-3",
                "loan_id", "loan-3"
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
        assertThat(bridge.internalAttribution().get("conflict_label")).isEqualTo("platform_weak_business_strong");
    }

    @Test
    void buildAttributionBridgeFlagsStrongPlatformWeakBusinessWhenOnlyClickIdentifierMatches() {
        Map<String, String> touchpoint = Map.of(
                "channel", "meta",
                "campaign_id", "campaign-4",
                "ad_group_id", "ad-group-4",
                "keyword_id", "keyword-4",
                "click_identifier", "fbclid-4"
        );
        Map<String, String> funnelEvent = Map.of(
                "click_identifier", "fbclid-4",
                "event_type", "application_submitted",
                "event_time", "2026-04-18T10:00:00Z"
        );

        AttributionService.AttributionBridgeResult bridge =
                AttributionService.buildAttributionBridge(touchpoint, funnelEvent);

        assertThat(bridge.platformAttribution().get("attribution_strength")).isEqualTo("strong");
        assertThat(bridge.internalAttribution().get("attribution_strength")).isEqualTo("weak");
        assertThat(bridge.internalAttribution().get("conflict_label")).isEqualTo("platform_strong_business_weak");
    }
}
