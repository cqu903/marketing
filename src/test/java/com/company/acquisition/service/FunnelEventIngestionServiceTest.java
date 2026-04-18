package com.company.acquisition.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.company.acquisition.connectors.FunnelEventsClient;
import com.company.acquisition.domain.funnel.FunnelEvent;
import com.company.acquisition.repository.FunnelEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

class FunnelEventIngestionServiceTest {

    @Test
    void ingestLatestWindowPersistsSupportedEventsWithinWindowAndPreservesBusinessAttributes() {
        FunnelEventRepository funnelEventRepository = Mockito.mock(FunnelEventRepository.class);
        FunnelEventsClient funnelEventsClient = Mockito.mock(FunnelEventsClient.class);
        when(funnelEventRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        when(funnelEventRepository.existsByEventTypeAndEventTimeAndUserIdAndApplicationIdAndLoanId(
                Mockito.anyString(),
                Mockito.any(),
                Mockito.anyString(),
                Mockito.any(),
                Mockito.any()
        )).thenReturn(false);
        FunnelEventIngestionService ingestionService = new FunnelEventIngestionService(
                funnelEventRepository,
                funnelEventsClient,
                new ObjectMapper()
        );

        OffsetDateTime windowStart = OffsetDateTime.parse("2026-04-18T10:00:00Z");
        OffsetDateTime windowEnd = OffsetDateTime.parse("2026-04-18T11:00:00Z");
        when(funnelEventsClient.fetchRows(windowStart, windowEnd)).thenReturn(List.of(
                row("registration", windowStart.minusMinutes(5), "user-1", null, null, Map.of("source", "internal-crm")),
                row("application_submitted", windowStart.plusMinutes(5), "user-1", "app-1", null, Map.of(
                        "source", "internal-crm",
                        "product_type", "installment-loan",
                        "requested_amount", "6000"
                )),
                row("approval_rejected", windowStart.plusMinutes(15), "user-1", "app-1", null, Map.of(
                        "source", "risk-engine",
                        "rejection_reason", "affordability"
                )),
                row("funding_disbursed", windowEnd.plusMinutes(5), "user-1", "app-1", "loan-1", Map.of(
                        "source", "loan-core",
                        "funded_amount", "5800"
                ))
        ));

        FunnelEventIngestionService.IngestionReport report = ingestionService.ingestLatestWindow(windowStart, windowEnd);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<FunnelEvent>> saved = ArgumentCaptor.forClass(List.class);
        verify(funnelEventRepository).saveAll(saved.capture());

        assertThat(report.persistedCount()).isEqualTo(2);
        assertThat(report.validationErrors()).isEmpty();
        assertThat(saved.getValue()).hasSize(2);
        assertThat(saved.getValue()).extracting(FunnelEvent::getEventType)
                .containsExactly("application_submitted", "approval_rejected");
        assertThat(saved.getValue().getFirst().getApplicationId()).isEqualTo("app-1");
        assertThat(saved.getValue().getFirst().getPayloadJson())
                .contains("requested_amount")
                .contains("installment-loan");
        assertThat(saved.getValue().getLast().getPayloadJson()).contains("rejection_reason");
        assertThat(saved.getValue()).allSatisfy(event -> {
            assertThat(event.getEventTime()).isNotNull();
            assertThat(event.getPayloadJson()).contains("event_type");
        });
    }

    @Test
    void ingestLatestWindowSkipsInvalidRowsAndAlreadyPersistedEvents() {
        FunnelEventRepository funnelEventRepository = Mockito.mock(FunnelEventRepository.class);
        FunnelEventsClient funnelEventsClient = Mockito.mock(FunnelEventsClient.class);
        when(funnelEventRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        FunnelEventIngestionService ingestionService = new FunnelEventIngestionService(
                funnelEventRepository,
                funnelEventsClient,
                new ObjectMapper()
        );

        OffsetDateTime windowStart = OffsetDateTime.parse("2026-04-18T10:00:00Z");
        OffsetDateTime windowEnd = OffsetDateTime.parse("2026-04-18T11:00:00Z");
        OffsetDateTime duplicateTime = windowStart.plusMinutes(10);
        when(funnelEventsClient.fetchRows(windowStart, windowEnd)).thenReturn(List.of(
                row("approval_pending", windowStart.plusMinutes(5), "user-1", "app-1", null, Map.of("source", "risk-engine")),
                row("funding_disbursed", windowStart.plusMinutes(15), "user-1", "app-1", null, Map.of("source", "loan-core")),
                row("funding_disbursed", duplicateTime, "user-1", "app-1", "loan-9", Map.of("source", "loan-core"))
        ));
        when(funnelEventRepository.existsByEventTypeAndEventTimeAndUserIdAndApplicationIdAndLoanId(
                "funding_disbursed",
                duplicateTime,
                "user-1",
                "app-1",
                "loan-9"
        )).thenReturn(true);

        FunnelEventIngestionService.IngestionReport report = ingestionService.ingestLatestWindow(windowStart, windowEnd);

        assertThat(report.persistedCount()).isZero();
        assertThat(report.validationErrors())
                .containsExactly(
                        "row 1: unsupported event_type 'approval_pending'",
                        "row 2: funding_disbursed requires loan_id"
                );
        verify(funnelEventRepository, Mockito.never()).saveAll(anyList());
    }

    @Test
    void getTimelineReturnsChronologicalEventsAcrossUserApplicationAndLoanIdentities() {
        FunnelEventRepository funnelEventRepository = Mockito.mock(FunnelEventRepository.class);
        FunnelEventsClient funnelEventsClient = Mockito.mock(FunnelEventsClient.class);
        FunnelEventIngestionService ingestionService = new FunnelEventIngestionService(
                funnelEventRepository,
                funnelEventsClient,
                new ObjectMapper()
        );

        FunnelEvent registration = storedEvent(1L, "registration", "2026-04-18T10:00:00Z", "user-1", null, null);
        FunnelEvent application = storedEvent(2L, "application_submitted", "2026-04-18T10:05:00Z", "user-1", "app-1", null);
        FunnelEvent funding = storedEvent(3L, "funding_disbursed", "2026-04-18T11:00:00Z", "user-1", "app-1", "loan-1");

        when(funnelEventRepository.findAllByUserIdOrderByEventTimeAsc("user-1"))
                .thenReturn(List.of(registration, application, funding));
        when(funnelEventRepository.findAllByApplicationIdOrderByEventTimeAsc("app-1"))
                .thenReturn(List.of(application, funding));
        when(funnelEventRepository.findAllByLoanIdOrderByEventTimeAsc("loan-1"))
                .thenReturn(List.of(funding));

        List<FunnelEvent> timeline = ingestionService.getTimeline("user-1", "app-1", "loan-1");

        assertThat(timeline).extracting(FunnelEvent::getId).containsExactly(1L, 2L, 3L);
        assertThat(timeline).extracting(FunnelEvent::getEventType)
                .containsExactly("registration", "application_submitted", "funding_disbursed");
    }

    private static Map<String, String> row(
            String eventType,
            OffsetDateTime eventTime,
            String userId,
            String applicationId,
            String loanId,
            Map<String, String> extraFields
    ) {
        var row = new java.util.LinkedHashMap<String, String>();
        row.put("event_type", eventType);
        row.put("event_time", eventTime.toString());
        row.put("user_id", userId);
        if (applicationId != null) {
            row.put("application_id", applicationId);
        }
        if (loanId != null) {
            row.put("loan_id", loanId);
        }
        row.putAll(extraFields);
        return row;
    }

    private static FunnelEvent storedEvent(
            Long id,
            String eventType,
            String eventTime,
            String userId,
            String applicationId,
            String loanId
    ) {
        FunnelEvent event = new FunnelEvent();
        event.setId(id);
        event.setEventType(eventType);
        event.setEventTime(OffsetDateTime.parse(eventTime));
        event.setUserId(userId);
        event.setApplicationId(applicationId);
        event.setLoanId(loanId);
        event.setPayloadJson("{\"event_type\":\"" + eventType + "\"}");
        return event;
    }
}
