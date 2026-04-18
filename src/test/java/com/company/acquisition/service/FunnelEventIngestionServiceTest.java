package com.company.acquisition.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
    void ingestFunnelEventsPersistsRegistrationThroughFundingEvents() {
        FunnelEventRepository funnelEventRepository = Mockito.mock(FunnelEventRepository.class);
        when(funnelEventRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        FunnelEventIngestionService ingestionService = new FunnelEventIngestionService(
                funnelEventRepository,
                new ObjectMapper()
        );

        OffsetDateTime eventTime = OffsetDateTime.parse("2026-04-18T10:15:00Z");
        ingestionService.ingestFunnelEvents(List.of(
                row("registration", eventTime, "user-1", "app-1", null),
                row("application_submitted", eventTime.plusMinutes(2), "user-1", "app-1", null),
                row("approval_passed", eventTime.plusMinutes(30), "user-1", "app-1", null),
                row("funding_disbursed", eventTime.plusHours(2), "user-1", "app-1", "loan-1")
        ));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<FunnelEvent>> saved = ArgumentCaptor.forClass(List.class);
        verify(funnelEventRepository).saveAll(saved.capture());

        assertThat(saved.getValue()).hasSize(4);
        assertThat(saved.getValue()).extracting(FunnelEvent::getEventType)
                .containsExactly("registration", "application_submitted", "approval_passed", "funding_disbursed");
        assertThat(saved.getValue().getFirst().getUserId()).isEqualTo("user-1");
        assertThat(saved.getValue().get(1).getApplicationId()).isEqualTo("app-1");
        assertThat(saved.getValue().getLast().getLoanId()).isEqualTo("loan-1");
        assertThat(saved.getValue()).allSatisfy(event -> {
            assertThat(event.getEventTime()).isNotNull();
            assertThat(event.getPayloadJson()).contains("event_type");
        });
    }

    @Test
    void ingestDefaultSnapshotSeedsOneEventPerCoreFunnelStage() {
        FunnelEventRepository funnelEventRepository = Mockito.mock(FunnelEventRepository.class);
        when(funnelEventRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        FunnelEventIngestionService ingestionService = new FunnelEventIngestionService(
                funnelEventRepository,
                new ObjectMapper()
        );

        ingestionService.ingestDefaultSnapshot();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<FunnelEvent>> saved = ArgumentCaptor.forClass(List.class);
        verify(funnelEventRepository).saveAll(saved.capture());

        assertThat(saved.getValue()).extracting(FunnelEvent::getEventType)
                .containsExactly("registration", "application_submitted", "approval_passed", "funding_disbursed");
    }

    private static Map<String, String> row(
            String eventType,
            OffsetDateTime eventTime,
            String userId,
            String applicationId,
            String loanId
    ) {
        var row = new java.util.LinkedHashMap<String, String>();
        row.put("event_type", eventType);
        row.put("event_time", eventTime.toString());
        row.put("user_id", userId);
        row.put("application_id", applicationId);
        if (loanId != null) {
            row.put("loan_id", loanId);
        }
        row.put("source", "internal-crm");
        return row;
    }
}
