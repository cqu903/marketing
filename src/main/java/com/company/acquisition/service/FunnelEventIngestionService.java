package com.company.acquisition.service;

import com.company.acquisition.connectors.FunnelEventsClient;
import com.company.acquisition.domain.funnel.FunnelEvent;
import com.company.acquisition.domain.funnel.FunnelEventType;
import com.company.acquisition.repository.FunnelEventRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class FunnelEventIngestionService {

    private final FunnelEventRepository funnelEventRepository;
    private final FunnelEventsClient funnelEventsClient;
    private final ObjectMapper objectMapper;

    public FunnelEventIngestionService(
            FunnelEventRepository funnelEventRepository,
            FunnelEventsClient funnelEventsClient,
            ObjectMapper objectMapper
    ) {
        this.funnelEventRepository = funnelEventRepository;
        this.funnelEventsClient = funnelEventsClient;
        this.objectMapper = objectMapper;
    }

    public void ingestDefaultSnapshot() {
        OffsetDateTime now = OffsetDateTime.now();
        ingestRows(List.of(
                defaultRow("registration", now.minusHours(2), "user-1", null, null),
                defaultRow("application_submitted", now.minusMinutes(90), "user-1", "app-1", null),
                defaultRow("approval_passed", now.minusMinutes(45), "user-1", "app-1", null),
                defaultRow("funding_disbursed", now.minusMinutes(5), "user-1", "app-1", "loan-1")
        ));
    }

    public void ingestFunnelEvents(List<Map<String, String>> rows) {
        ingestRows(rows);
    }

    public IngestionReport ingestLatestWindow(OffsetDateTime windowStart, OffsetDateTime windowEnd) {
        return ingestRows(funnelEventsClient.fetchRows(windowStart, windowEnd), windowStart, windowEnd);
    }

    public List<FunnelEvent> getTimeline(String userId, String applicationId, String loanId) {
        LinkedHashMap<Long, FunnelEvent> deduplicated = new LinkedHashMap<>();
        appendTimeline(deduplicated, userId == null ? List.of() : funnelEventRepository.findAllByUserIdOrderByEventTimeAsc(userId));
        appendTimeline(deduplicated, applicationId == null ? List.of() : funnelEventRepository.findAllByApplicationIdOrderByEventTimeAsc(applicationId));
        appendTimeline(deduplicated, loanId == null ? List.of() : funnelEventRepository.findAllByLoanIdOrderByEventTimeAsc(loanId));
        return deduplicated.values().stream()
                .sorted(Comparator.comparing(FunnelEvent::getEventTime).thenComparing(FunnelEvent::getId, Comparator.nullsLast(Long::compareTo)))
                .toList();
    }

    public record IngestionReport(long persistedCount, List<String> validationErrors) {
    }

    private void appendTimeline(Map<Long, FunnelEvent> target, List<FunnelEvent> events) {
        for (FunnelEvent event : events) {
            if (event.getId() != null) {
                target.putIfAbsent(event.getId(), event);
            }
        }
    }

    private IngestionReport ingestRows(List<Map<String, String>> rows) {
        return ingestRows(rows, null, null);
    }

    private IngestionReport ingestRows(
            List<Map<String, String>> rows,
            OffsetDateTime windowStart,
            OffsetDateTime windowEnd
    ) {
        List<FunnelEvent> events = new ArrayList<>();
        List<String> validationErrors = new ArrayList<>();
        if (rows == null || rows.isEmpty()) {
            return new IngestionReport(0, List.of());
        }

        for (int index = 0; index < rows.size(); index++) {
            Map<String, String> row = rows.get(index);
            try {
                FunnelEvent event = toEntity(row);
                if (!isWithinWindow(event.getEventTime(), windowStart, windowEnd)) {
                    continue;
                }
                if (alreadyPersisted(event)) {
                    continue;
                }
                events.add(event);
            } catch (IllegalArgumentException exception) {
                validationErrors.add("row " + (index + 1) + ": " + exception.getMessage());
            }
        }
        if (!events.isEmpty()) {
            funnelEventRepository.saveAll(events);
        }
        return new IngestionReport(events.size(), List.copyOf(validationErrors));
    }

    private FunnelEvent toEntity(Map<String, String> row) {
        FunnelEventType eventType = FunnelEventType.fromValue(value(row, "event_type"));
        OffsetDateTime eventTime = parseEventTime(value(row, "event_time"));
        String userId = requiredValue(row, "user_id");
        String applicationId = blankToNull(value(row, "application_id"));
        String loanId = blankToNull(value(row, "loan_id"));
        validateRequiredIds(eventType, applicationId, loanId);

        FunnelEvent event = new FunnelEvent();
        event.setEventType(eventType.value());
        event.setEventTime(eventTime);
        event.setUserId(userId);
        event.setApplicationId(applicationId);
        event.setLoanId(loanId);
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
        if (applicationId != null) {
            row.put("application_id", applicationId);
        }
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

    private String requiredValue(Map<String, String> row, String key) {
        String value = blankToNull(value(row, key));
        if (value == null) {
            throw new IllegalArgumentException(key + " is required");
        }
        return value;
    }

    private OffsetDateTime parseEventTime(String value) {
        try {
            return OffsetDateTime.parse(value);
        } catch (Exception exception) {
            throw new IllegalArgumentException("invalid event_time '" + value + "'", exception);
        }
    }

    private void validateRequiredIds(FunnelEventType eventType, String applicationId, String loanId) {
        if (requiresApplicationId(eventType) && applicationId == null) {
            throw new IllegalArgumentException(eventType.value() + " requires application_id");
        }
        if (eventType == FunnelEventType.FUNDING_DISBURSED && loanId == null) {
            throw new IllegalArgumentException("funding_disbursed requires loan_id");
        }
    }

    private boolean requiresApplicationId(FunnelEventType eventType) {
        return eventType != FunnelEventType.REGISTRATION;
    }

    private boolean isWithinWindow(OffsetDateTime eventTime, OffsetDateTime windowStart, OffsetDateTime windowEnd) {
        if (windowStart != null && eventTime.isBefore(windowStart)) {
            return false;
        }
        return windowEnd == null || !eventTime.isAfter(windowEnd);
    }

    private boolean alreadyPersisted(FunnelEvent event) {
        return funnelEventRepository.existsByEventTypeAndEventTimeAndUserIdAndApplicationIdAndLoanId(
                event.getEventType(),
                event.getEventTime(),
                event.getUserId(),
                event.getApplicationId(),
                event.getLoanId()
        );
    }

    private String blankToNull(String value) {
        return value.isBlank() ? null : value;
    }
}
