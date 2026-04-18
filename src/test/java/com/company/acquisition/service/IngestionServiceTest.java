package com.company.acquisition.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.company.acquisition.connectors.AppleSearchAdsClient;
import com.company.acquisition.connectors.GoogleAdsClient;
import com.company.acquisition.connectors.GooglePlayClient;
import com.company.acquisition.connectors.MetaAdsClient;
import com.company.acquisition.domain.acquisition.AcquisitionTouchpoint;
import com.company.acquisition.repository.AcquisitionTouchpointRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
                Map.entry("spend", "123.45"),
                Map.entry("impressions", "456"),
                Map.entry("clicks", "78"),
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
        assertThat(touchpoint.getPlatformSpend()).isEqualByComparingTo(new BigDecimal("123.45"));
        assertThat(touchpoint.getPlatformImpressions()).isEqualTo(456L);
        assertThat(touchpoint.getPlatformClicks()).isEqualTo(78L);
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
        when(googleAdsClient.fetchRows()).thenReturn(List.of(googleRow("g-campaign", touchTime)));
        when(metaAdsClient.fetchRows()).thenReturn(List.of(metaRow("m-campaign", touchTime.plusMinutes(1))));
        when(appleSearchAdsClient.fetchRows()).thenReturn(List.of(appleSearchAdsRow("a-campaign", touchTime.plusMinutes(2))));
        when(googlePlayClient.fetchRows()).thenReturn(List.of(googlePlayRow("p-campaign", touchTime.plusMinutes(3))));
        when(touchpointRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        ingestionService.ingestAllChannels();

        ArgumentCaptor<List<AcquisitionTouchpoint>> saved = ArgumentCaptor.forClass(List.class);
        verify(touchpointRepository).saveAll(saved.capture());

        assertThat(saved.getValue()).hasSize(4);
        assertThat(saved.getValue()).extracting(AcquisitionTouchpoint::getChannel)
                .containsExactlyInAnyOrder("google", "meta", "apple_search_ads", "google_play");
        assertThat(saved.getValue())
                .allSatisfy(touchpoint -> assertThat(touchpoint.getRawPayloadJson()).isNotBlank());
        assertThat(saved.getValue())
                .extracting(AcquisitionTouchpoint::getCampaignId)
                .containsExactlyInAnyOrder("g-campaign", "m-campaign", "a-campaign", "p-campaign");
        assertThat(saved.getValue())
                .extracting(AcquisitionTouchpoint::getAdGroupId)
                .containsExactlyInAnyOrder(
                        "g-campaign-group",
                        "m-campaign-group",
                        "a-campaign-group",
                        "p-campaign-group"
                );
        assertThat(saved.getValue())
                .extracting(AcquisitionTouchpoint::getClickIdentifier)
                .containsExactlyInAnyOrder(
                        "g-campaign-click",
                        "m-campaign-click",
                        "a-campaign-click",
                        "p-campaign-click"
                );
        assertThat(saved.getValue())
                .extracting(AcquisitionTouchpoint::getKeywordTextSnapshot)
                .containsExactlyInAnyOrder(
                        "g-campaign-text",
                        "m-campaign-text",
                        "a-campaign-text",
                        "p-campaign-text"
                );
    }

    @Test
    void ingestGoogleDropsDuplicateRowsWithinTheSameBatch() {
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

        OffsetDateTime touchTime = OffsetDateTime.parse("2026-04-18T10:30:00Z");
        Map<String, String> duplicateRow = googleRow("dup-campaign", touchTime);
        when(googleAdsClient.fetchRows()).thenReturn(List.of(duplicateRow, duplicateRow));
        when(touchpointRepository.findExistingIngestionFingerprints(anySet())).thenReturn(Set.of());
        when(touchpointRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        ingestionService.ingestGoogle();

        ArgumentCaptor<List<AcquisitionTouchpoint>> saved = ArgumentCaptor.forClass(List.class);
        verify(touchpointRepository).saveAll(saved.capture());
        assertThat(saved.getValue()).hasSize(1);
    }

    @Test
    void ingestGoogleSkipsRowsThatWereAlreadyPersistedInPreviousRuns() {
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

        OffsetDateTime touchTime = OffsetDateTime.parse("2026-04-18T11:00:00Z");
        when(googleAdsClient.fetchRows()).thenReturn(List.of(googleRow("existing-campaign", touchTime)));
        when(touchpointRepository.findExistingIngestionFingerprints(anySet()))
                .thenReturn(Set.of("google|existing-campaign|existing-campaign-group|existing-campaign-keyword|existing-campaign-creative|existing-campaign-click|existing-campaign-token|2026-04-18T11:00Z"));

        ingestionService.ingestGoogle();

        verify(touchpointRepository, never()).saveAll(anyList());
    }

    @Test
    void ingestAllChannelsSkipsInvalidRowsAndReportsValidationErrors() {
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

        OffsetDateTime touchTime = OffsetDateTime.parse("2026-04-18T11:30:00Z");
        when(googleAdsClient.fetchRows()).thenReturn(List.of(
                googleRow("valid-campaign", touchTime),
                Map.ofEntries(
                        Map.entry("campaign_id", "missing-time"),
                        Map.entry("ad_group_id", "missing-time-group"),
                        Map.entry("keyword_id", "missing-time-keyword")
                )
        ));
        when(metaAdsClient.fetchRows()).thenReturn(List.of(Map.ofEntries(
                Map.entry("campaign_id", "bad-time"),
                Map.entry("ad_set_id", "bad-time-group"),
                Map.entry("ad_id", "bad-time-ad"),
                Map.entry("touch_time", "not-a-time")
        )));
        when(appleSearchAdsClient.fetchRows()).thenReturn(List.of());
        when(googlePlayClient.fetchRows()).thenReturn(List.of());
        when(touchpointRepository.findExistingIngestionFingerprints(anySet())).thenReturn(Set.of());
        when(touchpointRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        IngestionService.IngestionReport report = ingestionService.ingestAllChannels();

        ArgumentCaptor<List<AcquisitionTouchpoint>> saved = ArgumentCaptor.forClass(List.class);
        verify(touchpointRepository).saveAll(saved.capture());
        assertThat(saved.getValue()).hasSize(1);
        assertThat(saved.getValue().getFirst().getCampaignId()).isEqualTo("valid-campaign");
        assertThat(report.persistedCount()).isEqualTo(1);
        assertThat(report.emptyChannels()).containsExactlyInAnyOrder("apple_search_ads", "google_play");
        assertThat(report.validationErrors()).hasSize(2);
        assertThat(report.validationErrors())
                .anySatisfy(error -> {
                    assertThat(error.channel()).isEqualTo("google");
                    assertThat(error.reason()).contains("Missing required field 'touch_time'");
                })
                .anySatisfy(error -> {
                    assertThat(error.channel()).isEqualTo("meta");
                    assertThat(error.reason()).contains("touch_time");
                });
    }

    @Test
    void ingestGoogleFailsFastWhenConnectorThrows() {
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
        when(googleAdsClient.fetchRows()).thenThrow(new IllegalStateException("connector offline"));

        assertThatThrownBy(ingestionService::ingestGoogle)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("connector offline");
        verify(touchpointRepository, never()).saveAll(anyList());
    }

    @Test
    void ingestAllChannelsRejectsRowsWithInvalidPlatformMetricFormats() {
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

        OffsetDateTime touchTime = OffsetDateTime.parse("2026-04-18T11:45:00Z");
        when(googleAdsClient.fetchRows()).thenReturn(List.of(Map.ofEntries(
                Map.entry("campaign_id", "bad-metrics"),
                Map.entry("ad_group_id", "bad-metrics-group"),
                Map.entry("keyword_id", "bad-metrics-keyword"),
                Map.entry("keyword_text", "bad metrics keyword"),
                Map.entry("touch_time", touchTime.toString()),
                Map.entry("spend", "abc"),
                Map.entry("impressions", "100"),
                Map.entry("clicks", "10")
        )));
        when(metaAdsClient.fetchRows()).thenReturn(List.of());
        when(appleSearchAdsClient.fetchRows()).thenReturn(List.of());
        when(googlePlayClient.fetchRows()).thenReturn(List.of());

        IngestionService.IngestionReport report = ingestionService.ingestAllChannels();

        verify(touchpointRepository, never()).saveAll(anyList());
        assertThat(report.persistedCount()).isZero();
        assertThat(report.validationErrors()).singleElement().satisfies(error -> {
            assertThat(error.channel()).isEqualTo("google");
            assertThat(error.reason()).contains("spend");
        });
    }

    private static Map<String, String> googleRow(String campaignId, OffsetDateTime touchTime) {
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
                Map.entry("spend", "10.50"),
                Map.entry("impressions", "100"),
                Map.entry("clicks", "5"),
                Map.entry("touch_time", touchTime.toString())
        );
    }

    private static Map<String, String> metaRow(String campaignId, OffsetDateTime touchTime) {
        return Map.ofEntries(
                Map.entry("campaign_id", campaignId),
                Map.entry("ad_set_id", campaignId + "-group"),
                Map.entry("ad_id", campaignId + "-keyword"),
                Map.entry("creative_id", campaignId + "-creative"),
                Map.entry("fbclid", campaignId + "-click"),
                Map.entry("landing_page_url", "https://example.com/" + campaignId),
                Map.entry("attribution_token", campaignId + "-token"),
                Map.entry("publisher_platform", "facebook"),
                Map.entry("country", "US"),
                Map.entry("keyword_text", campaignId + "-text"),
                Map.entry("spend", "7.25"),
                Map.entry("impressions", "80"),
                Map.entry("clicks", "6"),
                Map.entry("touch_time", touchTime.toString())
        );
    }

    private static Map<String, String> appleSearchAdsRow(String campaignId, OffsetDateTime touchTime) {
        return Map.ofEntries(
                Map.entry("campaignId", campaignId),
                Map.entry("adGroupId", campaignId + "-group"),
                Map.entry("keywordId", campaignId + "-keyword"),
                Map.entry("creativeSetId", campaignId + "-creative"),
                Map.entry("tapId", campaignId + "-click"),
                Map.entry("orgId", campaignId + "-token"),
                Map.entry("deviceClass", "iphone"),
                Map.entry("countryOrRegion", "SG"),
                Map.entry("keyword", campaignId + "-text"),
                Map.entry("localSpend", "5.75"),
                Map.entry("impressions", "50"),
                Map.entry("taps", "4"),
                Map.entry("touchTime", touchTime.toString())
        );
    }

    private static Map<String, String> googlePlayRow(String campaignId, OffsetDateTime touchTime) {
        return Map.ofEntries(
                Map.entry("campaign", campaignId),
                Map.entry("adGroup", campaignId + "-group"),
                Map.entry("keyword", campaignId + "-keyword"),
                Map.entry("creativeAssetId", campaignId + "-creative"),
                Map.entry("gclid", campaignId + "-click"),
                Map.entry("referrer", "https://play.google.com/store/apps/details?id=" + campaignId),
                Map.entry("installReferrer", campaignId + "-token"),
                Map.entry("devicePlatform", "android"),
                Map.entry("storeCountry", "IN"),
                Map.entry("searchTerm", campaignId + "-text"),
                Map.entry("cost", "8.40"),
                Map.entry("impressions", "120"),
                Map.entry("clicks", "9"),
                Map.entry("eventTime", touchTime.toString())
        );
    }
}
