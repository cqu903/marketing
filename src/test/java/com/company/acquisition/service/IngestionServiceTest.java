package com.company.acquisition.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.company.acquisition.connectors.AppleSearchAdsClient;
import com.company.acquisition.connectors.GoogleAdsClient;
import com.company.acquisition.connectors.GooglePlayClient;
import com.company.acquisition.connectors.MetaAdsClient;
import com.company.acquisition.domain.acquisition.AcquisitionTouchpoint;
import com.company.acquisition.repository.AcquisitionTouchpointRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

class IngestionServiceTest {

    @Test
    void ingestsGoogleRowsIntoNormalizedTouchpointsUsingExpectedFieldContract() {
        GoogleAdsClient googleAdsClient = Mockito.mock(GoogleAdsClient.class);
        MetaAdsClient metaAdsClient = Mockito.mock(MetaAdsClient.class);
        AppleSearchAdsClient appleSearchAdsClient = Mockito.mock(AppleSearchAdsClient.class);
        GooglePlayClient googlePlayClient = Mockito.mock(GooglePlayClient.class);
        AcquisitionTouchpointRepository touchpointRepository = Mockito.mock(AcquisitionTouchpointRepository.class);
        IngestionService ingestionService = new IngestionService(
                googleAdsClient,
                metaAdsClient,
                appleSearchAdsClient,
                googlePlayClient,
                touchpointRepository,
                new ObjectMapper()
        );

        OffsetDateTime touchTime = OffsetDateTime.parse("2026-04-18T09:30:00Z");
        when(googleAdsClient.fetchRows()).thenReturn(List.of(Map.ofEntries(
                Map.entry("campaign_id", "campaign-101"),
                Map.entry("ad_group_id", "adgroup-22"),
                Map.entry("keyword_id", "keyword-9"),
                Map.entry("creative_id", "creative-7"),
                Map.entry("click_identifier", "gclid-abc"),
                Map.entry("referrer", "https://example.com/landing"),
                Map.entry("attribution_token", "attr-token-9"),
                Map.entry("device_platform", "android"),
                Map.entry("geography", "SG"),
                Map.entry("keyword_text", "best puzzle app"),
                Map.entry("touch_time", touchTime.toString())
        )));
        when(touchpointRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        ingestionService.ingestGoogle();

        ArgumentCaptor<List<AcquisitionTouchpoint>> saved = ArgumentCaptor.forClass(List.class);
        verify(touchpointRepository).saveAll(saved.capture());

        assertThat(saved.getValue()).hasSize(1);
        AcquisitionTouchpoint touchpoint = saved.getValue().getFirst();
        assertThat(touchpoint.getChannel()).isEqualTo("google");
        assertThat(touchpoint.getCampaignId()).isEqualTo("campaign-101");
        assertThat(touchpoint.getAdGroupId()).isEqualTo("adgroup-22");
        assertThat(touchpoint.getKeywordId()).isEqualTo("keyword-9");
        assertThat(touchpoint.getCreativeId()).isEqualTo("creative-7");
        assertThat(touchpoint.getClickIdentifier()).isEqualTo("gclid-abc");
        assertThat(touchpoint.getReferrer()).isEqualTo("https://example.com/landing");
        assertThat(touchpoint.getAttributionToken()).isEqualTo("attr-token-9");
        assertThat(touchpoint.getDevicePlatform()).isEqualTo("android");
        assertThat(touchpoint.getGeography()).isEqualTo("SG");
        assertThat(touchpoint.getKeywordTextSnapshot()).isEqualTo("best puzzle app");
        assertThat(touchpoint.getTouchTime()).isEqualTo(touchTime);
        assertThat(touchpoint.getRawPayloadJson()).isNotBlank().contains("campaign_id");
    }

    @Test
    void ingestAllChannelsPersistsRowsFromAllConnectors() {
        GoogleAdsClient googleAdsClient = Mockito.mock(GoogleAdsClient.class);
        MetaAdsClient metaAdsClient = Mockito.mock(MetaAdsClient.class);
        AppleSearchAdsClient appleSearchAdsClient = Mockito.mock(AppleSearchAdsClient.class);
        GooglePlayClient googlePlayClient = Mockito.mock(GooglePlayClient.class);
        AcquisitionTouchpointRepository touchpointRepository = Mockito.mock(AcquisitionTouchpointRepository.class);
        IngestionService ingestionService = new IngestionService(
                googleAdsClient,
                metaAdsClient,
                appleSearchAdsClient,
                googlePlayClient,
                touchpointRepository,
                new ObjectMapper()
        );

        OffsetDateTime touchTime = OffsetDateTime.parse("2026-04-18T10:00:00Z");
        when(googleAdsClient.fetchRows()).thenReturn(List.of(row("g-campaign", touchTime)));
        when(metaAdsClient.fetchRows()).thenReturn(List.of(row("m-campaign", touchTime.plusMinutes(1))));
        when(appleSearchAdsClient.fetchRows()).thenReturn(List.of(row("a-campaign", touchTime.plusMinutes(2))));
        when(googlePlayClient.fetchRows()).thenReturn(List.of(row("p-campaign", touchTime.plusMinutes(3))));
        when(touchpointRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        ingestionService.ingestAllChannels();

        ArgumentCaptor<List<AcquisitionTouchpoint>> saved = ArgumentCaptor.forClass(List.class);
        verify(touchpointRepository).saveAll(saved.capture());

        assertThat(saved.getValue()).hasSize(4);
        assertThat(saved.getValue()).extracting(AcquisitionTouchpoint::getChannel)
                .containsExactlyInAnyOrder("google", "meta", "apple_search_ads", "google_play");
        assertThat(saved.getValue())
                .allSatisfy(touchpoint -> assertThat(touchpoint.getRawPayloadJson()).isNotBlank());
    }

    private static Map<String, String> row(String campaignId, OffsetDateTime touchTime) {
        return Map.ofEntries(
                Map.entry("campaign_id", campaignId),
                Map.entry("ad_group_id", campaignId + "-group"),
                Map.entry("keyword_id", campaignId + "-keyword"),
                Map.entry("creative_id", campaignId + "-creative"),
                Map.entry("click_identifier", campaignId + "-click"),
                Map.entry("referrer", "https://example.com/" + campaignId),
                Map.entry("attribution_token", campaignId + "-token"),
                Map.entry("device_platform", "ios"),
                Map.entry("geography", "US"),
                Map.entry("keyword_text", campaignId + "-text"),
                Map.entry("touch_time", touchTime.toString())
        );
    }
}
