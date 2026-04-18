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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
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

    public List<Map<String, Object>> findBridgeDrilldown(
            String channel,
            String campaignId,
            String adGroupId,
            String keywordId
    ) {
        return attributionBridgeRepository.findAll().stream()
                .map(this::toDrilldown)
                .filter(item -> matchesFilter(channel, (String) item.get("channel")))
                .filter(item -> matchesFilter(campaignId, (String) item.get("campaign_id")))
                .filter(item -> matchesFilter(adGroupId, (String) item.get("ad_group_id")))
                .filter(item -> matchesFilter(keywordId, (String) item.get("keyword_id")))
                .sorted(Comparator.comparing(
                                (Map<String, Object> item) -> (OffsetDateTime) item.get("resolved_at"),
                                Comparator.nullsLast(Comparator.naturalOrder())
                        )
                        .thenComparing(
                                (Map<String, Object> item) -> (Long) item.get("bridge_id"),
                                Comparator.nullsLast(Long::compareTo)
                        ))
                .toList();
    }

    public static AttributionBridgeResult buildAttributionBridge(
            Map<String, String> touchpoint,
            Map<String, String> funnelEvent
    ) {
        String userId = value(funnelEvent, "user_id");
        String applicationId = value(funnelEvent, "application_id");
        String loanId = value(funnelEvent, "loan_id");
        Set<String> matchedKeys = matchedKeys(touchpoint, funnelEvent);
        String platformStrength = platformStrength(matchedKeys);
        String businessStrength = businessStrength(matchedKeys);
        String conflictLabel = conflictLabel(platformStrength, businessStrength);

        Map<String, String> platformAttribution = new LinkedHashMap<>();
        platformAttribution.put("truth_type", "platform_truth");
        platformAttribution.put("channel", value(touchpoint, "channel"));
        platformAttribution.put("campaign_id", value(touchpoint, "campaign_id"));
        platformAttribution.put("ad_group_id", value(touchpoint, "ad_group_id"));
        platformAttribution.put("keyword_id", value(touchpoint, "keyword_id"));
        putIfPresent(platformAttribution, "creative_id", value(touchpoint, "creative_id"));
        putIfPresent(platformAttribution, "click_identifier", value(touchpoint, "click_identifier"));
        putIfPresent(platformAttribution, "attribution_token", value(touchpoint, "attribution_token"));
        putIfPresent(platformAttribution, "referrer", value(touchpoint, "referrer"));
        platformAttribution.put("attribution_strength", platformStrength);
        putIfPresent(platformAttribution, "matched_on", joinMatchedKeys(
                matchedKeys,
                Set.of("click_identifier", "attribution_token", "referrer")
        ));

        Map<String, String> internalAttribution = new LinkedHashMap<>();
        internalAttribution.put("truth_type", "business_truth");
        internalAttribution.put("channel", value(touchpoint, "channel"));
        internalAttribution.put("campaign_id", value(touchpoint, "campaign_id"));
        internalAttribution.put("ad_group_id", value(touchpoint, "ad_group_id"));
        internalAttribution.put("keyword_id", value(touchpoint, "keyword_id"));
        putIfPresent(internalAttribution, "user_id", userId);
        putIfPresent(internalAttribution, "application_id", applicationId);
        putIfPresent(internalAttribution, "loan_id", loanId);
        putIfPresent(internalAttribution, "event_type", value(funnelEvent, "event_type"));
        putIfPresent(internalAttribution, "event_time", value(funnelEvent, "event_time"));
        internalAttribution.put("attribution_strength", businessStrength);
        internalAttribution.put("conflict_label", conflictLabel);
        putIfPresent(internalAttribution, "matched_on", joinMatchedKeys(
                matchedKeys,
                Set.of("user_id", "application_id", "loan_id")
        ));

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

        Map<String, String> touchpointPayload = payloadIdentifiers(touchpoint.getRawPayloadJson());
        Map<String, String> touchpointData = new LinkedHashMap<>();
        touchpointData.put("channel", nullSafe(touchpoint.getChannel()));
        touchpointData.put("campaign_id", nullSafe(touchpoint.getCampaignId()));
        touchpointData.put("ad_group_id", nullSafe(touchpoint.getAdGroupId()));
        touchpointData.put("keyword_id", nullSafe(touchpoint.getKeywordId()));
        touchpointData.put("creative_id", nullSafe(touchpoint.getCreativeId()));
        touchpointData.put("user_id", nullSafe(firstNonBlank(touchpoint.getUserId(), touchpointPayload.get("user_id"))));
        touchpointData.put("application_id", nullSafe(firstNonBlank(touchpoint.getApplicationId(), touchpointPayload.get("application_id"))));
        touchpointData.put("loan_id", nullSafe(touchpointPayload.get("loan_id")));
        touchpointData.put("click_identifier", nullSafe(firstNonBlank(touchpoint.getClickIdentifier(), touchpointPayload.get("click_identifier"))));
        touchpointData.put("attribution_token", nullSafe(firstNonBlank(touchpoint.getAttributionToken(), touchpointPayload.get("attribution_token"))));
        touchpointData.put("referrer", nullSafe(firstNonBlank(touchpoint.getReferrer(), touchpointPayload.get("referrer"))));

        Map<String, String> eventPayload = payloadIdentifiers(funnelEvent.getPayloadJson());
        Map<String, String> funnelData = new LinkedHashMap<>();
        funnelData.put("user_id", nullSafe(funnelEvent.getUserId()));
        funnelData.put("application_id", nullSafe(funnelEvent.getApplicationId()));
        funnelData.put("loan_id", nullSafe(funnelEvent.getLoanId()));
        funnelData.put("event_type", nullSafe(funnelEvent.getEventType()));
        funnelData.put("event_time", funnelEvent.getEventTime() == null ? "" : funnelEvent.getEventTime().toString());
        funnelData.put("click_identifier", nullSafe(eventPayload.get("click_identifier")));
        funnelData.put("attribution_token", nullSafe(eventPayload.get("attribution_token")));
        funnelData.put("referrer", nullSafe(eventPayload.get("referrer")));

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

    private Map<String, Object> toDrilldown(AttributionBridge bridge) {
        Map<String, String> platformAttribution = readJsonMap(bridge.getPlatformAttributionJson());
        Map<String, String> internalAttribution = readJsonMap(bridge.getInternalAttributionJson());

        Map<String, Object> drilldown = new LinkedHashMap<>();
        drilldown.put("bridge_id", bridge.getId());
        drilldown.put("touchpoint_id", bridge.getTouchpointId());
        drilldown.put("funnel_event_id", bridge.getFunnelEventId());
        drilldown.put("user_id", bridge.getUserId());
        drilldown.put("application_id", firstNonBlank(bridge.getApplicationId(), internalAttribution.get("application_id")));
        drilldown.put("loan_id", firstNonBlank(bridge.getLoanId(), internalAttribution.get("loan_id")));
        drilldown.put("channel", firstNonBlank(platformAttribution.get("channel"), internalAttribution.get("channel")));
        drilldown.put("campaign_id", firstNonBlank(platformAttribution.get("campaign_id"), internalAttribution.get("campaign_id")));
        drilldown.put("ad_group_id", firstNonBlank(platformAttribution.get("ad_group_id"), internalAttribution.get("ad_group_id")));
        drilldown.put("keyword_id", firstNonBlank(platformAttribution.get("keyword_id"), internalAttribution.get("keyword_id")));
        drilldown.put("conflict_label", internalAttribution.get("conflict_label"));
        drilldown.put("platform_attribution_strength", platformAttribution.get("attribution_strength"));
        drilldown.put("business_attribution_strength", internalAttribution.get("attribution_strength"));
        drilldown.put("resolved_at", bridge.getResolvedAt());
        drilldown.put("platform_attribution", platformAttribution);
        drilldown.put("internal_attribution", internalAttribution);
        return drilldown;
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

        if (sameValue(touchpointIdentifiers.loanId(), eventIdentifiers.loanId())) {
            score += 110;
        }
        if (sameValue(touchpointIdentifiers.clickIdentifier(), eventIdentifiers.clickIdentifier())) {
            score += 120;
        }
        if (sameValue(touchpointIdentifiers.attributionToken(), eventIdentifiers.attributionToken())) {
            score += 115;
        }
        if (sameValue(touchpointIdentifiers.referrer(), eventIdentifiers.referrer())) {
            score += 110;
        }
        if (sameValue(touchpointIdentifiers.applicationId(), eventIdentifiers.applicationId())) {
            score += 90;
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

    private static Set<String> matchedKeys(Map<String, String> touchpoint, Map<String, String> funnelEvent) {
        Set<String> matches = new LinkedHashSet<>();
        for (String key : List.of("click_identifier", "attribution_token", "referrer", "user_id", "application_id", "loan_id")) {
            if (sameNonBlankValue(value(touchpoint, key), value(funnelEvent, key))) {
                matches.add(key);
            }
        }
        return matches;
    }

    private static boolean sameNonBlankValue(String left, String right) {
        return !left.isBlank() && left.equals(right);
    }

    private static String platformStrength(Set<String> matchedKeys) {
        return intersects(matchedKeys, Set.of("click_identifier", "attribution_token", "referrer")) ? "strong" : "weak";
    }

    private static String businessStrength(Set<String> matchedKeys) {
        return intersects(matchedKeys, Set.of("application_id", "loan_id")) ? "strong" : "weak";
    }

    private static String conflictLabel(String platformStrength, String businessStrength) {
        return "platform_" + platformStrength + "_business_" + businessStrength;
    }

    private static boolean intersects(Set<String> values, Set<String> targets) {
        Set<String> overlap = new HashSet<>(values);
        overlap.retainAll(targets);
        return !overlap.isEmpty();
    }

    private static String joinMatchedKeys(Set<String> matchedKeys, Set<String> allowedKeys) {
        String joined = matchedKeys.stream()
                .filter(allowedKeys::contains)
                .reduce((left, right) -> left + "," + right)
                .orElse("");
        return joined.isBlank() ? null : joined;
    }

    private static void putIfPresent(Map<String, String> target, String key, String value) {
        if (value != null && !value.isEmpty()) {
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
                firstNonBlank(touchpoint.getClickIdentifier(), payload.get("click_identifier")),
                firstNonBlank(touchpoint.getAttributionToken(), payload.get("attribution_token")),
                firstNonBlank(touchpoint.getReferrer(), payload.get("referrer"))
        );
    }

    private IdentifierSet identifiersFor(FunnelEvent event) {
        Map<String, String> payload = payloadIdentifiers(event.getPayloadJson());
        return new IdentifierSet(
                firstNonBlank(event.getUserId(), payload.get("user_id")),
                firstNonBlank(event.getApplicationId(), payload.get("application_id")),
                firstNonBlank(event.getLoanId(), payload.get("loan_id")),
                payload.get("click_identifier"),
                payload.get("attribution_token"),
                payload.get("referrer")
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

    private Map<String, String> readJsonMap(String payloadJson) {
        if (payloadJson == null || payloadJson.isBlank()) {
            return Map.of();
        }
        try {
            Map<String, Object> payload = objectMapper.readValue(payloadJson, JSON_MAP);
            Map<String, String> values = new LinkedHashMap<>();
            for (Map.Entry<String, Object> entry : payload.entrySet()) {
                if (entry.getValue() instanceof String stringValue && !stringValue.isBlank()) {
                    values.put(entry.getKey(), stringValue);
                }
            }
            return Map.copyOf(values);
        } catch (Exception exception) {
            return Map.of();
        }
    }

    private boolean matchesFilter(String filter, String value) {
        return filter == null || filter.isBlank() || filter.equalsIgnoreCase(value);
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
            String clickIdentifier,
            String attributionToken,
            String referrer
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
