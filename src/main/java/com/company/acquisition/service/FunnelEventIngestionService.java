package com.company.acquisition.service;

import com.company.acquisition.domain.funnel.FunnelEvent;
import com.company.acquisition.repository.FunnelEventRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class FunnelEventIngestionService {

    private final FunnelEventRepository funnelEventRepository;
    private final ObjectMapper objectMapper;

    public FunnelEventIngestionService(
            FunnelEventRepository funnelEventRepository,
            ObjectMapper objectMapper
    ) {
        this.funnelEventRepository = funnelEventRepository;
        this.objectMapper = objectMapper;
    }

    public void ingestDefaultSnapshot() {
        OffsetDateTime now = OffsetDateTime.now();
        ingestFunnelEvents(List.of(
                defaultRow("registration", now.minusHours(2), "user-1", "app-1", null),
                defaultRow("application_submitted", now.minusMinutes(90), "user-1", "app-1", null),
                defaultRow("approval_passed", now.minusMinutes(45), "user-1", "app-1", null),
                defaultRow("funding_disbursed", now.minusMinutes(5), "user-1", "app-1", "loan-1")
        ));
    }

    public void ingestFunnelEvents(List<Map<String, String>> rows) {
        List<FunnelEvent> events = rows.stream()
                .map(this::toEntity)
                .toList();

        if (!events.isEmpty()) {
            funnelEventRepository.saveAll(events);
        }
    }

    private FunnelEvent toEntity(Map<String, String> row) {
        FunnelEvent event = new FunnelEvent();
        event.setEventType(value(row, "event_type"));
        event.setEventTime(OffsetDateTime.parse(value(row, "event_time")));
        event.setUserId(value(row, "user_id"));
        event.setApplicationId(blankToNull(value(row, "application_id")));
        event.setLoanId(blankToNull(value(row, "loan_id")));
        event.setPayloadJson(writeJson(row));
        return event;
    }

    private Map<String, String> defaultRow(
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
        row.put("source", "bootstrap");
        return row;
    }

    private String writeJson(Map<String, String> row) {
        try {
            return objectMapper.writeValueAsString(row);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to serialize funnel event payload", exception);
        }
    }

    private String value(Map<String, String> row, String key) {
        String value = row.get(key);
        return value == null ? "" : value;
    }

    private String blankToNull(String value) {
        return value.isBlank() ? null : value;
    }
}
