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
import java.util.List;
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
        assertThat(bridge.getInternalAttributionJson()).contains("loan-1");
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
}
