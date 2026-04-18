package com.company.acquisition.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.company.acquisition.domain.acquisition.AcquisitionTouchpoint;
import com.company.acquisition.domain.acquisition.AttributionBridge;
import com.company.acquisition.domain.funnel.FunnelEvent;
import com.company.acquisition.repository.AcquisitionTouchpointRepository;
import com.company.acquisition.repository.AttributionBridgeRepository;
import com.company.acquisition.repository.FunnelEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

class PersistedAttributionServiceTest {

    @Test
    void buildAndPersistBridgesLinksTouchpointsToStoredFunnelEvents() {
        AcquisitionTouchpointRepository touchpointRepository = Mockito.mock(AcquisitionTouchpointRepository.class);
        FunnelEventRepository funnelEventRepository = Mockito.mock(FunnelEventRepository.class);
        AttributionBridgeRepository attributionBridgeRepository = Mockito.mock(AttributionBridgeRepository.class);
        when(attributionBridgeRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        AttributionService attributionService = new AttributionService(
                touchpointRepository,
                funnelEventRepository,
                attributionBridgeRepository,
                new ObjectMapper()
        );

        when(touchpointRepository.findAll()).thenReturn(List.of(storedTouchpoint(11L, "user-1", "app-1")));
        when(funnelEventRepository.findAll()).thenReturn(List.of(storedFundingEvent(21L, "user-1", "app-1", "loan-1")));

        attributionService.buildAndPersistBridges();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<AttributionBridge>> saved = ArgumentCaptor.forClass(List.class);
        verify(attributionBridgeRepository).saveAll(saved.capture());

        assertThat(saved.getValue()).hasSize(1);
        AttributionBridge bridge = saved.getValue().getFirst();
        assertThat(bridge.getTouchpointId()).isEqualTo(11L);
        assertThat(bridge.getFunnelEventId()).isEqualTo(21L);
        assertThat(bridge.getUserId()).isEqualTo("user-1");
        assertThat(bridge.getApplicationId()).isEqualTo("app-1");
        assertThat(bridge.getLoanId()).isEqualTo("loan-1");
        assertThat(bridge.getPlatformAttributionJson()).contains("campaign-1");
        assertThat(bridge.getPlatformAttributionJson()).contains("platform_truth");
        assertThat(bridge.getInternalAttributionJson()).contains("loan-1");
        assertThat(bridge.getInternalAttributionJson()).contains("business_truth");
        assertThat(bridge.getInternalAttributionJson()).contains("platform_weak_business_strong");
        assertThat(bridge.getResolvedAt()).isNotNull();
    }

    @Test
    void buildAndPersistBridgesSkipsUnmatchedTouchpoints() {
        AcquisitionTouchpointRepository touchpointRepository = Mockito.mock(AcquisitionTouchpointRepository.class);
        FunnelEventRepository funnelEventRepository = Mockito.mock(FunnelEventRepository.class);
        AttributionBridgeRepository attributionBridgeRepository = Mockito.mock(AttributionBridgeRepository.class);
        AttributionService attributionService = new AttributionService(
                touchpointRepository,
                funnelEventRepository,
                attributionBridgeRepository,
                new ObjectMapper()
        );

        when(touchpointRepository.findAll()).thenReturn(List.of(storedTouchpoint(11L, "user-1", "app-1")));
        when(funnelEventRepository.findAll()).thenReturn(List.of(storedFundingEvent(21L, "user-2", "app-2", "loan-2")));

        attributionService.buildAndPersistBridges();

        verify(attributionBridgeRepository, Mockito.never()).saveAll(anyList());
    }

    @Test
    void buildAndPersistBridgesMatchesByClickIdentifierWhenBusinessIdsAreMissing() {
        AcquisitionTouchpointRepository touchpointRepository = Mockito.mock(AcquisitionTouchpointRepository.class);
        FunnelEventRepository funnelEventRepository = Mockito.mock(FunnelEventRepository.class);
        AttributionBridgeRepository attributionBridgeRepository = Mockito.mock(AttributionBridgeRepository.class);
        when(attributionBridgeRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        AttributionService attributionService = new AttributionService(
                touchpointRepository,
                funnelEventRepository,
                attributionBridgeRepository,
                new ObjectMapper()
        );

        AcquisitionTouchpoint touchpoint = storedTouchpoint(11L, null, null);
        touchpoint.setClickIdentifier("click-bridge-1");
        when(touchpointRepository.findAll()).thenReturn(List.of(touchpoint));
        when(funnelEventRepository.findAll()).thenReturn(List.of(
                storedEventWithPayload(
                        31L,
                        "application_submitted",
                        "2026-04-18T10:00:00Z",
                        null,
                        "app-9",
                        null,
                        "{\"event_type\":\"application_submitted\",\"click_identifier\":\"click-bridge-1\"}"
                )
        ));

        attributionService.buildAndPersistBridges();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<AttributionBridge>> saved = ArgumentCaptor.forClass(List.class);
        verify(attributionBridgeRepository).saveAll(saved.capture());

        assertThat(saved.getValue()).hasSize(1);
        AttributionBridge bridge = saved.getValue().getFirst();
        assertThat(bridge.getFunnelEventId()).isEqualTo(31L);
        assertThat(bridge.getApplicationId()).isEqualTo("app-9");
    }

    @Test
    void buildAndPersistBridgesPrefersPostTouchStrongIdMatchOverEarlierSameUserEvent() {
        AcquisitionTouchpointRepository touchpointRepository = Mockito.mock(AcquisitionTouchpointRepository.class);
        FunnelEventRepository funnelEventRepository = Mockito.mock(FunnelEventRepository.class);
        AttributionBridgeRepository attributionBridgeRepository = Mockito.mock(AttributionBridgeRepository.class);
        when(attributionBridgeRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        AttributionService attributionService = new AttributionService(
                touchpointRepository,
                funnelEventRepository,
                attributionBridgeRepository,
                new ObjectMapper()
        );

        when(touchpointRepository.findAll()).thenReturn(List.of(storedTouchpoint(11L, "user-1", "app-2")));
        when(funnelEventRepository.findAll()).thenReturn(List.of(
                storedEventWithPayload(
                        21L,
                        "funding_disbursed",
                        "2026-04-18T07:30:00Z",
                        "user-1",
                        "app-1",
                        "loan-1",
                        "{\"event_type\":\"funding_disbursed\"}"
                ),
                storedFundingEvent(22L, "user-1", "app-2", "loan-2")
        ));

        attributionService.buildAndPersistBridges();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<AttributionBridge>> saved = ArgumentCaptor.forClass(List.class);
        verify(attributionBridgeRepository).saveAll(saved.capture());

        assertThat(saved.getValue()).hasSize(1);
        AttributionBridge bridge = saved.getValue().getFirst();
        assertThat(bridge.getFunnelEventId()).isEqualTo(22L);
        assertThat(bridge.getApplicationId()).isEqualTo("app-2");
        assertThat(bridge.getLoanId()).isEqualTo("loan-2");
    }

    @Test
    void buildAndPersistBridgesResolvesMultipleTouchpointsAcrossApplicationsUsingStrongestAvailableIds() {
        AcquisitionTouchpointRepository touchpointRepository = Mockito.mock(AcquisitionTouchpointRepository.class);
        FunnelEventRepository funnelEventRepository = Mockito.mock(FunnelEventRepository.class);
        AttributionBridgeRepository attributionBridgeRepository = Mockito.mock(AttributionBridgeRepository.class);
        when(attributionBridgeRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        AttributionService attributionService = new AttributionService(
                touchpointRepository,
                funnelEventRepository,
                attributionBridgeRepository,
                new ObjectMapper()
        );

        AcquisitionTouchpoint clickMatchedTouchpoint = storedTouchpoint(11L, "user-77", null);
        clickMatchedTouchpoint.setClickIdentifier("click-app-1");
        AcquisitionTouchpoint applicationMatchedTouchpoint = storedTouchpoint(12L, "user-77", "app-2");
        applicationMatchedTouchpoint.setClickIdentifier("click-app-2");

        when(touchpointRepository.findAll()).thenReturn(List.of(clickMatchedTouchpoint, applicationMatchedTouchpoint));
        when(funnelEventRepository.findAll()).thenReturn(List.of(
                storedEventWithPayload(
                        31L,
                        "application_submitted",
                        "2026-04-18T10:00:00Z",
                        "user-77",
                        "app-1",
                        null,
                        "{\"event_type\":\"application_submitted\",\"click_identifier\":\"click-app-1\"}"
                ),
                storedFundingEvent(32L, "user-77", "app-2", "loan-2")
        ));

        attributionService.buildAndPersistBridges();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<AttributionBridge>> saved = ArgumentCaptor.forClass(List.class);
        verify(attributionBridgeRepository).saveAll(saved.capture());

        assertThat(saved.getValue()).hasSize(2);
        assertThat(saved.getValue())
                .extracting(AttributionBridge::getTouchpointId, AttributionBridge::getFunnelEventId, AttributionBridge::getApplicationId)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple(11L, 31L, "app-1"),
                        org.assertj.core.groups.Tuple.tuple(12L, 32L, "app-2")
                );
    }

    @Test
    void buildAndPersistBridgesMatchesLateArrivingLoanEventWhenOnlyLoanIdRemains() {
        AcquisitionTouchpointRepository touchpointRepository = Mockito.mock(AcquisitionTouchpointRepository.class);
        FunnelEventRepository funnelEventRepository = Mockito.mock(FunnelEventRepository.class);
        AttributionBridgeRepository attributionBridgeRepository = Mockito.mock(AttributionBridgeRepository.class);
        when(attributionBridgeRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        AttributionService attributionService = new AttributionService(
                touchpointRepository,
                funnelEventRepository,
                attributionBridgeRepository,
                new ObjectMapper()
        );

        AcquisitionTouchpoint touchpoint = storedTouchpoint(11L, null, null);
        touchpoint.setRawPayloadJson("{\"loan_id\":\"loan-late-1\"}");

        when(touchpointRepository.findAll()).thenReturn(List.of(touchpoint));
        when(funnelEventRepository.findAll()).thenReturn(List.of(
                storedEventWithPayload(
                        41L,
                        "approval_passed",
                        "2026-04-18T09:00:00Z",
                        "user-late-1",
                        "app-late-1",
                        null,
                        "{\"event_type\":\"approval_passed\"}"
                ),
                storedEventWithPayload(
                        42L,
                        "funding_disbursed",
                        "2026-04-18T13:00:00Z",
                        null,
                        null,
                        "loan-late-1",
                        "{\"event_type\":\"funding_disbursed\",\"loan_id\":\"loan-late-1\"}"
                )
        ));

        attributionService.buildAndPersistBridges();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<AttributionBridge>> saved = ArgumentCaptor.forClass(List.class);
        verify(attributionBridgeRepository).saveAll(saved.capture());

        assertThat(saved.getValue()).hasSize(1);
        AttributionBridge bridge = saved.getValue().getFirst();
        assertThat(bridge.getTouchpointId()).isEqualTo(11L);
        assertThat(bridge.getFunnelEventId()).isEqualTo(42L);
        assertThat(bridge.getLoanId()).isEqualTo("loan-late-1");
        assertThat(bridge.getApplicationId()).isNull();
    }

    @Test
    void buildAndPersistBridgesPrefersDirectClickIdentifierMatchOverConflictingApplicationOnlyMatch() {
        AcquisitionTouchpointRepository touchpointRepository = Mockito.mock(AcquisitionTouchpointRepository.class);
        FunnelEventRepository funnelEventRepository = Mockito.mock(FunnelEventRepository.class);
        AttributionBridgeRepository attributionBridgeRepository = Mockito.mock(AttributionBridgeRepository.class);
        when(attributionBridgeRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        AttributionService attributionService = new AttributionService(
                touchpointRepository,
                funnelEventRepository,
                attributionBridgeRepository,
                new ObjectMapper()
        );

        AcquisitionTouchpoint touchpoint = storedTouchpoint(11L, "user-conflict-1", "app-conflict-1");
        touchpoint.setClickIdentifier("click-direct-1");

        when(touchpointRepository.findAll()).thenReturn(List.of(touchpoint));
        when(funnelEventRepository.findAll()).thenReturn(List.of(
                storedEventWithPayload(
                        51L,
                        "application_submitted",
                        "2026-04-18T10:00:00Z",
                        "user-conflict-1",
                        "app-conflict-2",
                        null,
                        "{\"event_type\":\"application_submitted\",\"click_identifier\":\"click-direct-1\"}"
                ),
                storedEventWithPayload(
                        52L,
                        "application_submitted",
                        "2026-04-18T11:00:00Z",
                        "user-conflict-1",
                        "app-conflict-1",
                        null,
                        "{\"event_type\":\"application_submitted\"}"
                )
        ));

        attributionService.buildAndPersistBridges();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<AttributionBridge>> saved = ArgumentCaptor.forClass(List.class);
        verify(attributionBridgeRepository).saveAll(saved.capture());

        assertThat(saved.getValue()).hasSize(1);
        AttributionBridge bridge = saved.getValue().getFirst();
        assertThat(bridge.getFunnelEventId()).isEqualTo(51L);
        assertThat(bridge.getApplicationId()).isEqualTo("app-conflict-2");
        assertThat(bridge.getInternalAttributionJson()).contains("platform_strong_business_weak");
    }

    @Test
    void findBridgeDrilldownFiltersBySourceAndReturnsSourceDimensions() throws Exception {
        AcquisitionTouchpointRepository touchpointRepository = Mockito.mock(AcquisitionTouchpointRepository.class);
        FunnelEventRepository funnelEventRepository = Mockito.mock(FunnelEventRepository.class);
        AttributionBridgeRepository attributionBridgeRepository = Mockito.mock(AttributionBridgeRepository.class);
        AttributionService attributionService = new AttributionService(
                touchpointRepository,
                funnelEventRepository,
                attributionBridgeRepository,
                new ObjectMapper()
        );

        when(attributionBridgeRepository.findAll()).thenReturn(List.of(
                bridge(
                        91L,
                        11L,
                        21L,
                        "{\"truth_type\":\"platform_truth\",\"channel\":\"google\",\"campaign_id\":\"campaign-1\",\"ad_group_id\":\"ad-group-1\",\"keyword_id\":\"keyword-1\",\"attribution_strength\":\"strong\"}",
                        "{\"truth_type\":\"business_truth\",\"channel\":\"google\",\"campaign_id\":\"campaign-1\",\"ad_group_id\":\"ad-group-1\",\"keyword_id\":\"keyword-1\",\"application_id\":\"app-1\",\"loan_id\":\"loan-1\",\"attribution_strength\":\"strong\",\"conflict_label\":\"platform_strong_business_strong\"}",
                        "2026-04-18T11:00:00Z"
                ),
                bridge(
                        92L,
                        12L,
                        22L,
                        "{\"truth_type\":\"platform_truth\",\"channel\":\"google\",\"campaign_id\":\"campaign-1\",\"ad_group_id\":\"ad-group-2\",\"keyword_id\":\"keyword-2\",\"attribution_strength\":\"weak\"}",
                        "{\"truth_type\":\"business_truth\",\"channel\":\"google\",\"campaign_id\":\"campaign-1\",\"ad_group_id\":\"ad-group-2\",\"keyword_id\":\"keyword-2\",\"application_id\":\"app-2\",\"attribution_strength\":\"strong\",\"conflict_label\":\"platform_weak_business_strong\"}",
                        "2026-04-18T12:00:00Z"
                ),
                bridge(
                        93L,
                        13L,
                        23L,
                        "{\"truth_type\":\"platform_truth\",\"channel\":\"meta\",\"campaign_id\":\"campaign-9\",\"ad_group_id\":\"ad-group-9\",\"keyword_id\":\"keyword-9\",\"attribution_strength\":\"weak\"}",
                        "{\"truth_type\":\"business_truth\",\"channel\":\"meta\",\"campaign_id\":\"campaign-9\",\"ad_group_id\":\"ad-group-9\",\"keyword_id\":\"keyword-9\",\"application_id\":\"app-9\",\"attribution_strength\":\"weak\",\"conflict_label\":\"platform_weak_business_weak\"}",
                        "2026-04-18T13:00:00Z"
                )
        ));

        Method method = AttributionService.class.getMethod(
                "findBridgeDrilldown",
                String.class,
                String.class,
                String.class,
                String.class
        );

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> results = (List<Map<String, Object>>) method.invoke(
                attributionService,
                "google",
                "campaign-1",
                "ad-group-1",
                "keyword-1"
        );

        assertThat(results).hasSize(1);
        assertThat(results.getFirst()).containsEntry("bridge_id", 91L);
        assertThat(results.getFirst()).containsEntry("touchpoint_id", 11L);
        assertThat(results.getFirst()).containsEntry("funnel_event_id", 21L);
        assertThat(results.getFirst()).containsEntry("channel", "google");
        assertThat(results.getFirst()).containsEntry("campaign_id", "campaign-1");
        assertThat(results.getFirst()).containsEntry("ad_group_id", "ad-group-1");
        assertThat(results.getFirst()).containsEntry("keyword_id", "keyword-1");
        assertThat(results.getFirst()).containsEntry("conflict_label", "platform_strong_business_strong");
    }

    private static AcquisitionTouchpoint storedTouchpoint(Long id, String userId, String applicationId) {
        AcquisitionTouchpoint touchpoint = new AcquisitionTouchpoint();
        touchpoint.setId(id);
        touchpoint.setChannel("google");
        touchpoint.setCampaignId("campaign-1");
        touchpoint.setAdGroupId("ad-group-1");
        touchpoint.setKeywordId("keyword-1");
        touchpoint.setUserId(userId);
        touchpoint.setApplicationId(applicationId);
        touchpoint.setTouchTime(OffsetDateTime.parse("2026-04-18T08:00:00Z"));
        return touchpoint;
    }

    private static FunnelEvent storedFundingEvent(Long id, String userId, String applicationId, String loanId) {
        FunnelEvent event = new FunnelEvent();
        event.setId(id);
        event.setEventType("funding_disbursed");
        event.setEventTime(OffsetDateTime.parse("2026-04-18T10:00:00Z"));
        event.setUserId(userId);
        event.setApplicationId(applicationId);
        event.setLoanId(loanId);
        event.setPayloadJson("{\"event_type\":\"funding_disbursed\"}");
        return event;
    }

    private static FunnelEvent storedEventWithPayload(
            Long id,
            String eventType,
            String eventTime,
            String userId,
            String applicationId,
            String loanId,
            String payloadJson
    ) {
        FunnelEvent event = new FunnelEvent();
        event.setId(id);
        event.setEventType(eventType);
        event.setEventTime(OffsetDateTime.parse(eventTime));
        event.setUserId(userId);
        event.setApplicationId(applicationId);
        event.setLoanId(loanId);
        event.setPayloadJson(payloadJson);
        return event;
    }

    private static AttributionBridge bridge(
            Long id,
            Long touchpointId,
            Long funnelEventId,
            String platformAttributionJson,
            String internalAttributionJson,
            String resolvedAt
    ) {
        AttributionBridge bridge = new AttributionBridge();
        bridge.setId(id);
        bridge.setTouchpointId(touchpointId);
        bridge.setFunnelEventId(funnelEventId);
        bridge.setPlatformAttributionJson(platformAttributionJson);
        bridge.setInternalAttributionJson(internalAttributionJson);
        bridge.setResolvedAt(OffsetDateTime.parse(resolvedAt));
        return bridge;
    }
}
