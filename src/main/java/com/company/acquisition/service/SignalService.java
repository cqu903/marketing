package com.company.acquisition.service;

import com.company.acquisition.domain.acquisition.AcquisitionTouchpoint;
import com.company.acquisition.domain.acquisition.AttributionBridge;
import com.company.acquisition.domain.funnel.FunnelEvent;
import com.company.acquisition.repository.AcquisitionTouchpointRepository;
import com.company.acquisition.repository.AttributionBridgeRepository;
import com.company.acquisition.repository.FunnelEventRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class SignalService {

    private static final Set<String> COMPETITOR_TOKENS = Set.of("moneylion", "sofi", "creditninja", "upstart", "lendingclub");
    private static final List<String> SUPPORTED_SIGNAL_TYPES = List.of(
            "keyword_trend_signal",
            "auction_signal",
            "competitor_signal",
            "funnel_quality_signal",
            "aggregator_signal"
    );

    public record KeywordSignalResult(
            String channel,
            String keywordKey,
            String signalType,
            Map<String, Object> payload,
            BigDecimal spend,
            long impressions,
            long clicks,
            long touchpoints,
            long attributedFundingCount
    ) {
    }

    private final AcquisitionTouchpointRepository touchpointRepository;
    private final AttributionBridgeRepository attributionBridgeRepository;
    private final FunnelEventRepository funnelEventRepository;

    public SignalService(
            AcquisitionTouchpointRepository touchpointRepository,
            AttributionBridgeRepository attributionBridgeRepository,
            FunnelEventRepository funnelEventRepository
    ) {
        this.touchpointRepository = touchpointRepository;
        this.attributionBridgeRepository = attributionBridgeRepository;
        this.funnelEventRepository = funnelEventRepository;
    }

    public SignalService(
            AcquisitionTouchpointRepository touchpointRepository,
            AttributionBridgeRepository attributionBridgeRepository
    ) {
        this(touchpointRepository, attributionBridgeRepository, null);
    }

    public List<KeywordSignalResult> buildKeywordSignals() {
        List<AcquisitionTouchpoint> touchpoints = touchpointRepository.findAll();
        List<AttributionBridge> attributionBridges = attributionBridgeRepository.findAll();
        List<FunnelEvent> funnelEvents = funnelEventRepository == null ? List.of() : funnelEventRepository.findAll();
        Map<String, Long> fundingByApplicationId = attributionBridges.stream()
                .filter(bridge -> bridge.getApplicationId() != null && bridge.getLoanId() != null)
                .collect(Collectors.groupingBy(bridge -> bridge.getApplicationId(), Collectors.counting()));

        return touchpoints.stream()
                .filter(touchpoint -> touchpoint.getKeywordTextSnapshot() != null)
                .collect(Collectors.groupingBy(
                        touchpoint -> normalizeKeyword(touchpoint.getKeywordTextSnapshot()),
                        java.util.LinkedHashMap::new,
                        Collectors.toList()
                ))
                .entrySet()
                .stream()
                .filter(entry -> !entry.getKey().isBlank())
                .flatMap(entry -> toKeywordSignals(
                        entry.getKey(),
                        entry.getValue(),
                        fundingByApplicationId,
                        attributionBridges,
                        funnelEvents
                ).stream())
                .toList();
    }

    public static String normalizeKeyword(String text) {
        if (text == null) {
            return "";
        }
        return text.toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{IsAlphabetic}\\p{IsDigit}]+", " ")
                .trim()
                .replaceAll("\\s+", " ");
    }

    public static Map<String, Object> computeKeywordTrendSignal(String keyword, List<Integer> history) {
        List<Integer> safeHistory = history == null ? Collections.emptyList() : history;
        String normalized = normalizeKeyword(keyword);
        String trendDirection = "flat";
        if (!safeHistory.isEmpty() && safeHistory.get(safeHistory.size() - 1) > safeHistory.get(0)) {
            trendDirection = "rising";
        }

        Map<String, Object> signal = new HashMap<>();
        signal.put("signal_type", "keyword_trend_signal");
        signal.put("signal_key", normalized);
        signal.put("trend_direction", trendDirection);
        signal.put("history", safeHistory);
        return signal;
    }

    public static Map<String, Object> computeCompetitorSignal(String competitor, List<String> keywords) {
        List<String> safeKeywords = keywords == null ? Collections.emptyList() : keywords;
        List<String> normalizedKeywords = safeKeywords.stream()
                .map(SignalService::normalizeKeyword)
                .filter(keyword -> !keyword.isBlank())
                .toList();

        Map<String, Object> signal = new HashMap<>();
        signal.put("signal_type", "competitor_signal");
        signal.put("competitor", competitor);
        signal.put("keyword_count", normalizedKeywords.size());
        signal.put("keywords", normalizedKeywords);
        return signal;
    }

    public static Map<String, Object> computeAuctionSignal(
            String keyword,
            BigDecimal spend,
            long impressions,
            long clicks
    ) {
        BigDecimal safeSpend = spend == null ? BigDecimal.ZERO : spend;
        BigDecimal averageCpc = clicks > 0
                ? safeSpend.divide(BigDecimal.valueOf(clicks), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal clickThroughRate = impressions > 0
                ? BigDecimal.valueOf(clicks)
                .divide(BigDecimal.valueOf(impressions), 4, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        String auctionPressure = averageCpc.compareTo(new BigDecimal("2.00")) >= 0
                ? "high"
                : averageCpc.compareTo(BigDecimal.ONE) >= 0 ? "medium" : "low";

        Map<String, Object> signal = new HashMap<>();
        signal.put("signal_type", "auction_signal");
        signal.put("signal_key", normalizeKeyword(keyword));
        signal.put("platform_spend", safeSpend);
        signal.put("platform_impressions", impressions);
        signal.put("platform_clicks", clicks);
        signal.put("average_cpc", averageCpc);
        signal.put("click_through_rate", clickThroughRate);
        signal.put("auction_pressure", auctionPressure);
        signal.put("supported_signal_types", SUPPORTED_SIGNAL_TYPES);
        return signal;
    }

    public static Map<String, Object> computeCompetitorKeywordSignal(String keyword) {
        String normalized = normalizeKeyword(keyword);
        List<String> detectedTerms = COMPETITOR_TOKENS.stream()
                .filter(normalized::contains)
                .sorted()
                .toList();

        Map<String, Object> signal = new HashMap<>();
        signal.put("signal_type", "competitor_signal");
        signal.put("signal_key", normalized);
        signal.put("competitor_keyword", !detectedTerms.isEmpty());
        signal.put("competitor_terms_detected", detectedTerms);
        signal.put("supported_signal_types", SUPPORTED_SIGNAL_TYPES);
        return signal;
    }

    private List<KeywordSignalResult> toKeywordSignals(
            String keywordKey,
            List<AcquisitionTouchpoint> touchpoints,
            Map<String, Long> fundingByApplicationId,
            List<AttributionBridge> attributionBridges,
            List<FunnelEvent> funnelEvents
    ) {
        List<Integer> history = touchpoints.stream()
                .filter(touchpoint -> touchpoint.getTouchTime() != null)
                .collect(Collectors.groupingBy(
                        touchpoint -> touchpoint.getTouchTime().toLocalDate(),
                        java.util.TreeMap::new,
                        Collectors.counting()
                ))
                .values()
                .stream()
                .map(Math::toIntExact)
                .toList();
        Map<String, Object> payload = new HashMap<>(computeKeywordTrendSignal(keywordKey, history));
        long attributedFundingCount = touchpoints.stream()
                .map(AcquisitionTouchpoint::getApplicationId)
                .filter(java.util.Objects::nonNull)
                .mapToLong(applicationId -> fundingByApplicationId.getOrDefault(applicationId, 0L))
                .sum();
        BigDecimal spend = touchpoints.stream()
                .map(AcquisitionTouchpoint::getPlatformSpend)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long impressions = touchpoints.stream()
                .map(AcquisitionTouchpoint::getPlatformImpressions)
                .filter(java.util.Objects::nonNull)
                .mapToLong(Long::longValue)
                .sum();
        long clicks = touchpoints.stream()
                .map(AcquisitionTouchpoint::getPlatformClicks)
                .filter(java.util.Objects::nonNull)
                .mapToLong(Long::longValue)
                .sum();
        payload.put("attributed_funding_count", Math.toIntExact(attributedFundingCount));
        payload.put("platform_spend", spend);
        payload.put("platform_impressions", impressions);
        payload.put("platform_clicks", clicks);
        payload.put("supported_signal_types", SUPPORTED_SIGNAL_TYPES);
        Map<String, Object> funnelQualityPayload = computeFunnelQualitySignal(keywordKey, touchpoints, attributionBridges, funnelEvents);

        List<KeywordSignalResult> results = new ArrayList<>();
        results.add(new KeywordSignalResult(
                touchpoints.getFirst().getChannel(),
                keywordKey,
                "keyword_trend_signal",
                Map.copyOf(payload),
                spend,
                impressions,
                clicks,
                touchpoints.size(),
                attributedFundingCount
        ));
        results.add(new KeywordSignalResult(
                touchpoints.getFirst().getChannel(),
                keywordKey,
                "auction_signal",
                Map.copyOf(computeAuctionSignal(keywordKey, spend, impressions, clicks)),
                spend,
                impressions,
                clicks,
                touchpoints.size(),
                attributedFundingCount
        ));
        results.add(new KeywordSignalResult(
                touchpoints.getFirst().getChannel(),
                keywordKey,
                "competitor_signal",
                Map.copyOf(computeCompetitorKeywordSignal(keywordKey)),
                spend,
                impressions,
                clicks,
                touchpoints.size(),
                attributedFundingCount
        ));
        results.add(new KeywordSignalResult(
                touchpoints.getFirst().getChannel(),
                keywordKey,
                "funnel_quality_signal",
                Map.copyOf(funnelQualityPayload),
                spend,
                impressions,
                clicks,
                touchpoints.size(),
                attributedFundingCount
        ));
        return results;
    }

    private Map<String, Object> computeFunnelQualitySignal(
            String keywordKey,
            List<AcquisitionTouchpoint> touchpoints,
            List<AttributionBridge> attributionBridges,
            List<FunnelEvent> funnelEvents
    ) {
        Set<String> userIds = new HashSet<>();
        Set<String> applicationIds = new HashSet<>();
        Set<String> loanIds = new HashSet<>();
        for (AcquisitionTouchpoint touchpoint : touchpoints) {
            addIfPresent(userIds, touchpoint.getUserId());
            addIfPresent(applicationIds, touchpoint.getApplicationId());
        }
        for (AttributionBridge bridge : attributionBridges) {
            if (!matchesAnyIdentifier(bridge, userIds, applicationIds, loanIds)) {
                continue;
            }
            addIfPresent(userIds, bridge.getUserId());
            addIfPresent(applicationIds, bridge.getApplicationId());
            addIfPresent(loanIds, bridge.getLoanId());
        }

        List<FunnelEvent> matchedEvents = funnelEvents.stream()
                .filter(event -> matchesAnyIdentifier(event, userIds, applicationIds, loanIds))
                .toList();
        int registrationCount = countDistinct(matchedEvents, "registration", FunnelEvent::getUserId);
        int applicationCount = countDistinct(matchedEvents, "application_submitted", FunnelEvent::getApplicationId);
        int approvalPassedCount = countDistinct(matchedEvents, "approval_passed", FunnelEvent::getApplicationId);
        int approvalRejectedCount = countDistinct(matchedEvents, "approval_rejected", FunnelEvent::getApplicationId);
        int fundingCount = countDistinctFunding(matchedEvents);

        BigDecimal registrationRate = safeRate(registrationCount, touchpoints.size());
        BigDecimal applicationRate = safeRate(applicationCount, registrationCount);
        BigDecimal approvalPassRate = safeRate(approvalPassedCount, approvalPassedCount + approvalRejectedCount);
        BigDecimal fundingRate = safeRate(fundingCount, approvalPassedCount);

        Map<String, Object> signal = new HashMap<>();
        signal.put("signal_type", "funnel_quality_signal");
        signal.put("signal_key", normalizeKeyword(keywordKey));
        signal.put("registration_count", registrationCount);
        signal.put("application_count", applicationCount);
        signal.put("approval_passed_count", approvalPassedCount);
        signal.put("approval_rejected_count", approvalRejectedCount);
        signal.put("funding_count", fundingCount);
        signal.put("registration_rate", registrationRate);
        signal.put("application_rate", applicationRate);
        signal.put("approval_pass_rate", approvalPassRate);
        signal.put("funding_rate", fundingRate);
        signal.put("stage_quality_tiers", Map.of(
                "registration", resolveStageTier(registrationRate),
                "application", resolveStageTier(applicationRate),
                "approval", resolveStageTier(approvalPassRate),
                "funding", resolveStageTier(fundingRate)
        ));
        signal.put("supported_signal_types", SUPPORTED_SIGNAL_TYPES);
        return signal;
    }

    private boolean matchesAnyIdentifier(
            AttributionBridge bridge,
            Set<String> userIds,
            Set<String> applicationIds,
            Set<String> loanIds
    ) {
        return contains(userIds, bridge.getUserId())
                || contains(applicationIds, bridge.getApplicationId())
                || contains(loanIds, bridge.getLoanId());
    }

    private boolean matchesAnyIdentifier(
            FunnelEvent event,
            Set<String> userIds,
            Set<String> applicationIds,
            Set<String> loanIds
    ) {
        return contains(userIds, event.getUserId())
                || contains(applicationIds, event.getApplicationId())
                || contains(loanIds, event.getLoanId());
    }

    private int countDistinct(List<FunnelEvent> matchedEvents, String eventType, java.util.function.Function<FunnelEvent, String> keyExtractor) {
        return (int) matchedEvents.stream()
                .filter(event -> eventType.equals(event.getEventType()))
                .map(keyExtractor)
                .filter(Objects::nonNull)
                .distinct()
                .count();
    }

    private int countDistinctFunding(List<FunnelEvent> matchedEvents) {
        return (int) matchedEvents.stream()
                .filter(event -> "funding_disbursed".equals(event.getEventType()))
                .map(event -> event.getLoanId() != null ? event.getLoanId() : event.getApplicationId())
                .filter(Objects::nonNull)
                .distinct()
                .count();
    }

    private BigDecimal safeRate(int numerator, int denominator) {
        if (denominator <= 0 || numerator <= 0) {
            return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(numerator)
                .divide(BigDecimal.valueOf(denominator), 4, RoundingMode.HALF_UP);
    }

    private String resolveStageTier(BigDecimal rate) {
        if (rate.compareTo(new BigDecimal("0.6000")) >= 0) {
            return "strong";
        }
        if (rate.compareTo(new BigDecimal("0.3000")) >= 0) {
            return "mixed";
        }
        return "weak";
    }

    private void addIfPresent(Set<String> values, String value) {
        if (value != null && !value.isBlank()) {
            values.add(value);
        }
    }

    private boolean contains(Set<String> values, String candidate) {
        return candidate != null && !candidate.isBlank() && values.contains(candidate);
    }
}
