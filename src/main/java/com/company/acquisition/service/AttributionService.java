package com.company.acquisition.service;

import com.company.acquisition.domain.acquisition.AcquisitionTouchpoint;
import com.company.acquisition.domain.acquisition.AttributionBridge;
import com.company.acquisition.domain.funnel.FunnelEvent;
import com.company.acquisition.repository.AcquisitionTouchpointRepository;
import com.company.acquisition.repository.AttributionBridgeRepository;
import com.company.acquisition.repository.FunnelEventRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
public class AttributionService {

    public record AttributionBridgeResult(
            String userId,
            String applicationId,
            String loanId,
            Map<String, String> platformAttribution,
            Map<String, String> internalAttribution,
            OffsetDateTime resolvedAt
    ) {
    }

    private final AcquisitionTouchpointRepository touchpointRepository;
    private final FunnelEventRepository funnelEventRepository;
    private final AttributionBridgeRepository attributionBridgeRepository;
    private final ObjectMapper objectMapper;
    private static final TypeReference<Map<String, Object>> JSON_MAP = new TypeReference<>() {
    };

    public AttributionService(
            AcquisitionTouchpointRepository touchpointRepository,
            FunnelEventRepository funnelEventRepository,
            AttributionBridgeRepository attributionBridgeRepository,
            ObjectMapper objectMapper
    ) {
        this.touchpointRepository = touchpointRepository;
        this.funnelEventRepository = funnelEventRepository;
        this.attributionBridgeRepository = attributionBridgeRepository;
        this.objectMapper = objectMapper;
    }

    public void buildAndPersistBridges() {
        List<AcquisitionTouchpoint> touchpoints = touchpointRepository.findAll();
        List<FunnelEvent> funnelEvents = funnelEventRepository.findAll();

        List<AttributionBridge> bridges = touchpoints.stream()
                .map(touchpoint -> toBridge(touchpoint, findMatchingEvent(touchpoint, funnelEvents)))
                .filter(java.util.Objects::nonNull)
                .toList();

        if (!bridges.isEmpty()) {
            attributionBridgeRepository.saveAll(bridges);
        }
    }

    public static AttributionBridgeResult buildAttributionBridge(
            Map<String, String> touchpoint,
            Map<String, String> funnelEvent
    ) {
        String userId = value(funnelEvent, "user_id");
        String applicationId = value(funnelEvent, "application_id");
        String loanId = value(funnelEvent, "loan_id");

        Map<String, String> platformAttribution = new LinkedHashMap<>();
        platformAttribution.put("channel", value(touchpoint, "channel"));
        platformAttribution.put("campaign_id", value(touchpoint, "campaign_id"));
        platformAttribution.put("ad_group_id", value(touchpoint, "ad_group_id"));
        platformAttribution.put("keyword_id", value(touchpoint, "keyword_id"));

        Map<String, String> internalAttribution = new LinkedHashMap<>();
        internalAttribution.put("channel", value(touchpoint, "channel"));
        internalAttribution.put("campaign_id", value(touchpoint, "campaign_id"));
        internalAttribution.put("ad_group_id", value(touchpoint, "ad_group_id"));
        internalAttribution.put("keyword_id", value(touchpoint, "keyword_id"));
        putIfPresent(internalAttribution, "application_id", applicationId);
        putIfPresent(internalAttribution, "loan_id", loanId);

        return new AttributionBridgeResult(
                userId,
                applicationId,
                loanId,
                Map.copyOf(platformAttribution),
                Map.copyOf(internalAttribution),
                OffsetDateTime.now()
        );
    }

    private AttributionBridge toBridge(AcquisitionTouchpoint touchpoint, FunnelEvent funnelEvent) {
        if (funnelEvent == null) {
            return null;
        }

        Map<String, String> touchpointData = new LinkedHashMap<>();
        touchpointData.put("channel", nullSafe(touchpoint.getChannel()));
        touchpointData.put("campaign_id", nullSafe(touchpoint.getCampaignId()));
        touchpointData.put("ad_group_id", nullSafe(touchpoint.getAdGroupId()));
        touchpointData.put("keyword_id", nullSafe(touchpoint.getKeywordId()));

        Map<String, String> funnelData = new LinkedHashMap<>();
        funnelData.put("user_id", nullSafe(funnelEvent.getUserId()));
        funnelData.put("application_id", nullSafe(funnelEvent.getApplicationId()));
        funnelData.put("loan_id", nullSafe(funnelEvent.getLoanId()));

        AttributionBridgeResult result = buildAttributionBridge(touchpointData, funnelData);

        AttributionBridge bridge = new AttributionBridge();
        bridge.setTouchpointId(touchpoint.getId());
        bridge.setFunnelEventId(funnelEvent.getId());
        bridge.setUserId(blankToNull(result.userId()));
        bridge.setApplicationId(blankToNull(result.applicationId()));
        bridge.setLoanId(blankToNull(result.loanId()));
        bridge.setPlatformAttributionJson(writeJson(result.platformAttribution()));
        bridge.setInternalAttributionJson(writeJson(result.internalAttribution()));
        bridge.setResolvedAt(result.resolvedAt());
        return bridge;
    }

    private FunnelEvent findMatchingEvent(AcquisitionTouchpoint touchpoint, List<FunnelEvent> funnelEvents) {
        return funnelEvents.stream()
                .map(event -> candidateFor(touchpoint, event))
                .flatMap(Optional::stream)
                .max(Comparator.comparingInt(AttributionCandidate::score)
                        .thenComparing(AttributionCandidate::eventTime, Comparator.reverseOrder())
                        .thenComparing(AttributionCandidate::eventId, Comparator.nullsLast(Long::compareTo)))
                .map(AttributionCandidate::event)
                .orElse(null);
    }

    private Optional<AttributionCandidate> candidateFor(AcquisitionTouchpoint touchpoint, FunnelEvent event) {
        if (touchpoint.getTouchTime() != null
                && event.getEventTime() != null
                && event.getEventTime().isBefore(touchpoint.getTouchTime())) {
            return Optional.empty();
        }

        IdentifierSet touchpointIdentifiers = identifiersFor(touchpoint);
        IdentifierSet eventIdentifiers = identifiersFor(event);
        int score = 0;

        if (sameValue(touchpointIdentifiers.applicationId(), eventIdentifiers.applicationId())) {
            score += 100;
        }
        if (sameValue(touchpointIdentifiers.loanId(), eventIdentifiers.loanId())) {
            score += 90;
        }
        if (sameValue(touchpointIdentifiers.clickIdentifier(), eventIdentifiers.clickIdentifier())) {
            score += 80;
        }
        if (sameValue(touchpointIdentifiers.userId(), eventIdentifiers.userId())) {
            score += 40;
        }

        if (score == 0) {
            return Optional.empty();
        }
        return Optional.of(new AttributionCandidate(event, score));
    }

    private String writeJson(Map<String, String> value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to serialize attribution payload", exception);
        }
    }

    private static String value(Map<String, String> data, String key) {
        String value = data.get(key);
        return value == null ? "" : value;
    }

    private static void putIfPresent(Map<String, String> target, String key, String value) {
        if (!value.isEmpty()) {
            target.put(key, value);
        }
    }

    private String nullSafe(String value) {
        return value == null ? "" : value;
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private IdentifierSet identifiersFor(AcquisitionTouchpoint touchpoint) {
        Map<String, String> payload = payloadIdentifiers(touchpoint.getRawPayloadJson());
        return new IdentifierSet(
                firstNonBlank(touchpoint.getUserId(), payload.get("user_id")),
                firstNonBlank(touchpoint.getApplicationId(), payload.get("application_id")),
                payload.get("loan_id"),
                firstNonBlank(
                        touchpoint.getClickIdentifier(),
                        touchpoint.getAttributionToken(),
                        payload.get("click_identifier"),
                        payload.get("attribution_token"),
                        payload.get("referrer")
                )
        );
    }

    private IdentifierSet identifiersFor(FunnelEvent event) {
        Map<String, String> payload = payloadIdentifiers(event.getPayloadJson());
        return new IdentifierSet(
                firstNonBlank(event.getUserId(), payload.get("user_id")),
                firstNonBlank(event.getApplicationId(), payload.get("application_id")),
                firstNonBlank(event.getLoanId(), payload.get("loan_id")),
                firstNonBlank(payload.get("click_identifier"), payload.get("attribution_token"), payload.get("referrer"))
        );
    }

    private Map<String, String> payloadIdentifiers(String payloadJson) {
        if (payloadJson == null || payloadJson.isBlank()) {
            return Map.of();
        }
        try {
            Map<String, Object> payload = objectMapper.readValue(payloadJson, JSON_MAP);
            Map<String, String> values = new HashMap<>();
            for (String key : List.of("user_id", "application_id", "loan_id", "click_identifier", "attribution_token", "referrer")) {
                Object value = payload.get(key);
                if (value instanceof String stringValue && !stringValue.isBlank()) {
                    values.put(key, stringValue);
                }
            }
            return values;
        } catch (Exception exception) {
            return Map.of();
        }
    }

    private boolean sameValue(String left, String right) {
        return left != null && right != null && left.equals(right);
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private record IdentifierSet(
            String userId,
            String applicationId,
            String loanId,
            String clickIdentifier
    ) {
    }

    private record AttributionCandidate(FunnelEvent event, int score) {

        private OffsetDateTime eventTime() {
            return event.getEventTime();
        }

        private Long eventId() {
            return event.getId();
        }
    }
}
