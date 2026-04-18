package com.company.acquisition.service;

import com.company.acquisition.domain.acquisition.AcquisitionTouchpoint;
import com.company.acquisition.domain.acquisition.AttributionBridge;
import com.company.acquisition.domain.funnel.FunnelEvent;
import com.company.acquisition.repository.AcquisitionTouchpointRepository;
import com.company.acquisition.repository.AttributionBridgeRepository;
import com.company.acquisition.repository.FunnelEventRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class SignalService {

    private static final Set<String> COMPETITOR_TOKENS = Set.of("moneylion", "sofi", "creditninja", "upstart", "lendingclub");
    private static final List<String> SUPPORTED_SIGNAL_TYPES = List.of(
            "keyword_trend_signal",
            "auction_signal",
            "competitor_signal",
            "funnel_quality_signal",
            "decision_support_signal",
            "channel_comparison_signal",
            "aggregator_signal"
    );

    public record SignalWindow(
            OffsetDateTime windowStart,
            OffsetDateTime windowEnd,
            String snapshotVersion
    ) {
    }

    public record KeywordSignalResult(
            String channel,
            String keywordKey,
            String signalType,
            String signalScope,
            Map<String, Object> payload,
            BigDecimal spend,
            long impressions,
            long clicks,
            long touchpoints,
            long attributedFundingCount,
            String snapshotVersion,
            OffsetDateTime windowStart,
            OffsetDateTime windowEnd
    ) {
    }

    private final AcquisitionTouchpointRepository touchpointRepository;
    private final AttributionBridgeRepository attributionBridgeRepository;
    private final FunnelEventRepository funnelEventRepository;

    @Autowired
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
        OffsetDateTime windowEnd = OffsetDateTime.now().withNano(0);
        OffsetDateTime windowStart = windowEnd.minusDays(6).toLocalDate().atStartOfDay().atOffset(windowEnd.getOffset());
        String snapshotVersion = windowStart.toLocalDate() + "_" + windowEnd.toLocalDate();
        return buildKeywordSignals(new SignalWindow(windowStart, windowEnd, snapshotVersion));
    }

    public List<KeywordSignalResult> buildKeywordSignals(SignalWindow window) {
        List<AcquisitionTouchpoint> touchpoints = touchpointRepository.findAll();
        List<AttributionBridge> attributionBridges = attributionBridgeRepository.findAll();
        List<FunnelEvent> funnelEvents = funnelEventRepository == null ? List.of() : funnelEventRepository.findAll();
        Map<String, Long> fundingByApplicationId = attributionBridges.stream()
                .filter(bridge -> bridge.getApplicationId() != null && bridge.getLoanId() != null)
                .collect(Collectors.groupingBy(bridge -> bridge.getApplicationId(), Collectors.counting()));

        List<AcquisitionTouchpoint> windowedTouchpoints = touchpoints.stream()
                .filter(touchpoint -> inWindow(touchpoint.getTouchTime(), window))
                .toList();
        List<FunnelEvent> windowedFunnelEvents = funnelEvents.stream()
                .filter(event -> inWindow(event.getEventTime(), window))
                .toList();

        return windowedTouchpoints.stream()
                .filter(touchpoint -> touchpoint.getKeywordTextSnapshot() != null)
                .collect(Collectors.groupingBy(
                        touchpoint -> normalizeKeyword(touchpoint.getKeywordTextSnapshot()),
                        LinkedHashMap::new,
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
                        windowedFunnelEvents,
                        window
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
            List<FunnelEvent> funnelEvents,
            SignalWindow window
    ) {
        List<KeywordSignalResult> results = new ArrayList<>();
        Map<String, ChannelMetrics> metricsByChannel = touchpoints.stream()
                .collect(Collectors.groupingBy(
                        AcquisitionTouchpoint::getChannel,
                        LinkedHashMap::new,
                        Collectors.collectingAndThen(Collectors.toList(), channelTouchpoints ->
                                buildChannelMetrics(keywordKey, channelTouchpoints, fundingByApplicationId, attributionBridges, funnelEvents, window))
                ));

        metricsByChannel.forEach((channel, metrics) -> {
            results.add(createSignalResult(channel, keywordKey, "keyword_trend_signal", "keyword", metrics.trendPayload(), metrics, window));
            results.add(createSignalResult(channel, keywordKey, "auction_signal", "keyword", metrics.auctionPayload(), metrics, window));
            results.add(createSignalResult(channel, keywordKey, "competitor_signal", "keyword", metrics.competitorPayload(), metrics, window));
            results.add(createSignalResult(channel, keywordKey, "funnel_quality_signal", "keyword", metrics.funnelQualityPayload(), metrics, window));
            results.add(createSignalResult(
                    channel,
                    keywordKey,
                    "decision_support_signal",
                    "keyword",
                    computeDecisionSupportSignal(keywordKey, channel, metrics, metricsByChannel, window),
                    metrics,
                    window
            ));
        });
        if (metricsByChannel.size() > 1) {
            ChannelMetrics aggregateMetrics = aggregateMetrics(metricsByChannel.values());
            results.add(createSignalResult(
                    "cross_channel",
                    keywordKey,
                    "channel_comparison_signal",
                    "keyword",
                    computeChannelComparisonSignal(keywordKey, metricsByChannel, window),
                    aggregateMetrics,
                    window
            ));
        }
        return results;
    }

    private ChannelMetrics buildChannelMetrics(
            String keywordKey,
            List<AcquisitionTouchpoint> channelTouchpoints,
            Map<String, Long> fundingByApplicationId,
            List<AttributionBridge> attributionBridges,
            List<FunnelEvent> funnelEvents,
            SignalWindow window
    ) {
        List<Integer> history = channelTouchpoints.stream()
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
        Map<LocalDate, Long> countsByDate = channelTouchpoints.stream()
                .filter(touchpoint -> touchpoint.getTouchTime() != null)
                .collect(Collectors.groupingBy(
                        touchpoint -> touchpoint.getTouchTime().toLocalDate(),
                        java.util.TreeMap::new,
                        Collectors.counting()
                ));
        List<Integer> expandedHistory = new ArrayList<>();
        for (LocalDate cursor = window.windowStart().toLocalDate(); !cursor.isAfter(window.windowEnd().toLocalDate()); cursor = cursor.plusDays(1)) {
            expandedHistory.add(Math.toIntExact(countsByDate.getOrDefault(cursor, 0L)));
        }
        long attributedFundingCount = channelTouchpoints.stream()
                .map(AcquisitionTouchpoint::getApplicationId)
                .filter(Objects::nonNull)
                .mapToLong(applicationId -> fundingByApplicationId.getOrDefault(applicationId, 0L))
                .sum();
        BigDecimal spend = channelTouchpoints.stream()
                .map(AcquisitionTouchpoint::getPlatformSpend)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long impressions = channelTouchpoints.stream()
                .map(AcquisitionTouchpoint::getPlatformImpressions)
                .filter(Objects::nonNull)
                .mapToLong(Long::longValue)
                .sum();
        long clicks = channelTouchpoints.stream()
                .map(AcquisitionTouchpoint::getPlatformClicks)
                .filter(Objects::nonNull)
                .mapToLong(Long::longValue)
                .sum();

        Map<String, Object> trendPayload = new HashMap<>(computeKeywordTrendSignal(keywordKey, history));
        enrichBasePayload(trendPayload, spend, impressions, clicks, attributedFundingCount, window);
        Map<String, Object> auctionPayload = new HashMap<>(computeAuctionSignal(keywordKey, spend, impressions, clicks));
        enrichBasePayload(auctionPayload, spend, impressions, clicks, attributedFundingCount, window);
        Map<String, Object> competitorPayload = new HashMap<>(computeCompetitorKeywordSignal(keywordKey));
        enrichBasePayload(competitorPayload, spend, impressions, clicks, attributedFundingCount, window);
        Map<String, Object> funnelPayload = computeFunnelQualitySignal(keywordKey, channelTouchpoints, attributionBridges, funnelEvents);
        enrichBasePayload(funnelPayload, spend, impressions, clicks, attributedFundingCount, window);

        return new ChannelMetrics(
                spend,
                impressions,
                clicks,
                channelTouchpoints.size(),
                attributedFundingCount,
                expandedHistory,
                trendPayload,
                auctionPayload,
                competitorPayload,
                funnelPayload
        );
    }

    private void enrichBasePayload(
            Map<String, Object> payload,
            BigDecimal spend,
            long impressions,
            long clicks,
            long attributedFundingCount,
            SignalWindow window
    ) {
        payload.put("attributed_funding_count", Math.toIntExact(attributedFundingCount));
        payload.put("platform_spend", spend);
        payload.put("platform_impressions", impressions);
        payload.put("platform_clicks", clicks);
        payload.put("snapshot_version", window.snapshotVersion());
        payload.put("window_start", window.windowStart().toString());
        payload.put("window_end", window.windowEnd().toString());
        payload.put("supported_signal_types", SUPPORTED_SIGNAL_TYPES);
    }

    private KeywordSignalResult createSignalResult(
            String channel,
            String keywordKey,
            String signalType,
            String signalScope,
            Map<String, Object> payload,
            ChannelMetrics metrics,
            SignalWindow window
    ) {
        return new KeywordSignalResult(
                channel,
                keywordKey,
                signalType,
                signalScope,
                Map.copyOf(payload),
                metrics.spend(),
                metrics.impressions(),
                metrics.clicks(),
                metrics.touchpoints(),
                metrics.attributedFundingCount(),
                window.snapshotVersion(),
                window.windowStart(),
                window.windowEnd()
        );
    }

    private Map<String, Object> computeDecisionSupportSignal(
            String keywordKey,
            String channel,
            ChannelMetrics metrics,
            Map<String, ChannelMetrics> metricsByChannel,
            SignalWindow window
    ) {
        BigDecimal averageCpc = valueAsBigDecimal(metrics.auctionPayload().get("average_cpc"));
        BigDecimal fundingRate = valueAsBigDecimal(metrics.funnelQualityPayload().get("funding_rate"));
        String costPressure = resolveCostPressure(averageCpc, fundingRate);
        String demandTrajectory = resolveDemandTrajectory(metrics.expandedHistory());
        String shareOpportunity = resolveShareOpportunity(channel, metrics, metricsByChannel, costPressure, demandTrajectory);

        Map<String, Object> signal = new HashMap<>();
        signal.put("signal_type", "decision_support_signal");
        signal.put("signal_key", normalizeKeyword(keywordKey));
        signal.put("snapshot_version", window.snapshotVersion());
        signal.put("window_start", window.windowStart().toString());
        signal.put("window_end", window.windowEnd().toString());
        signal.put("cost_pressure", costPressure);
        signal.put("share_opportunity", shareOpportunity);
        signal.put("demand_trajectory", demandTrajectory);
        signal.put("channel_fit", resolveChannelFit(channel));
        signal.put("auction_pressure", metrics.auctionPayload().get("auction_pressure"));
        signal.put("funding_rate", metrics.funnelQualityPayload().get("funding_rate"));
        signal.put("compared_channels", new ArrayList<>(metricsByChannel.keySet()));
        signal.put("supported_signal_types", SUPPORTED_SIGNAL_TYPES);
        return signal;
    }

    private Map<String, Object> computeChannelComparisonSignal(
            String keywordKey,
            Map<String, ChannelMetrics> metricsByChannel,
            SignalWindow window
    ) {
        List<Map<String, Object>> channelComparisons = new ArrayList<>();
        List<String> channelsWithRoom = new ArrayList<>();
        List<String> channelsOverheated = new ArrayList<>();

        metricsByChannel.forEach((channel, metrics) -> {
            BigDecimal averageCpc = valueAsBigDecimal(metrics.auctionPayload().get("average_cpc"));
            BigDecimal fundingRate = valueAsBigDecimal(metrics.funnelQualityPayload().get("funding_rate"));
            String costPressure = resolveCostPressure(averageCpc, fundingRate);
            String demandTrajectory = resolveDemandTrajectory(metrics.expandedHistory());
            String shareOpportunity = resolveShareOpportunity(
                    channel,
                    metrics,
                    metricsByChannel,
                    costPressure,
                    demandTrajectory
            );
            if ("high".equals(shareOpportunity)) {
                channelsWithRoom.add(channel);
            }
            if ("high".equals(costPressure) || "low".equals(shareOpportunity)) {
                channelsOverheated.add(channel);
            }
            channelComparisons.add(Map.of(
                    "channel", channel,
                    "cost_pressure", costPressure,
                    "share_opportunity", shareOpportunity,
                    "demand_trajectory", demandTrajectory,
                    "auction_pressure", metrics.auctionPayload().get("auction_pressure"),
                    "funding_rate", metrics.funnelQualityPayload().get("funding_rate")
            ));
        });

        Map<String, Object> signal = new HashMap<>();
        signal.put("signal_type", "channel_comparison_signal");
        signal.put("signal_key", normalizeKeyword(keywordKey));
        signal.put("snapshot_version", window.snapshotVersion());
        signal.put("window_start", window.windowStart().toString());
        signal.put("window_end", window.windowEnd().toString());
        signal.put("channel_comparison", channelComparisons);
        signal.put("channels_with_room", channelsWithRoom);
        signal.put("channels_overheated", channelsOverheated);
        signal.put("supported_signal_types", SUPPORTED_SIGNAL_TYPES);
        return signal;
    }

    private ChannelMetrics aggregateMetrics(Iterable<ChannelMetrics> channelMetrics) {
        BigDecimal spend = BigDecimal.ZERO;
        long impressions = 0L;
        long clicks = 0L;
        long touchpoints = 0L;
        long attributedFundingCount = 0L;
        for (ChannelMetrics metrics : channelMetrics) {
            spend = spend.add(metrics.spend());
            impressions += metrics.impressions();
            clicks += metrics.clicks();
            touchpoints += metrics.touchpoints();
            attributedFundingCount += metrics.attributedFundingCount();
        }
        return new ChannelMetrics(spend, impressions, clicks, touchpoints, attributedFundingCount, List.of(), Map.of(), Map.of(), Map.of(), Map.of());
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

    private String resolveCostPressure(BigDecimal averageCpc, BigDecimal fundingRate) {
        if (averageCpc.compareTo(new BigDecimal("2.00")) >= 0
                || (fundingRate.compareTo(BigDecimal.ZERO) > 0 && fundingRate.compareTo(new BigDecimal("0.3000")) <= 0)) {
            return "high";
        }
        if (averageCpc.compareTo(BigDecimal.ONE) >= 0
                || (fundingRate.compareTo(BigDecimal.ZERO) > 0 && fundingRate.compareTo(new BigDecimal("0.6000")) < 0)) {
            return "medium";
        }
        return "low";
    }

    private String resolveShareOpportunity(
            String channel,
            ChannelMetrics metrics,
            Map<String, ChannelMetrics> metricsByChannel,
            String costPressure,
            String demandTrajectory
    ) {
        BigDecimal channelSpend = metrics.spend();
        BigDecimal totalSpend = metricsByChannel.values().stream()
                .map(ChannelMetrics::spend)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal spendShare = totalSpend.signum() == 0
                ? BigDecimal.ZERO
                : channelSpend.divide(totalSpend, 4, RoundingMode.HALF_UP);
        if ("rising".equals(demandTrajectory) && "low".equals(costPressure) && spendShare.compareTo(new BigDecimal("0.5000")) < 0) {
            return "high";
        }
        if ("high".equals(costPressure)) {
            return "low";
        }
        return "medium";
    }

    private String resolveDemandTrajectory(List<Integer> expandedHistory) {
        if (expandedHistory == null || expandedHistory.isEmpty()) {
            return "flat";
        }
        int first = expandedHistory.getFirst();
        int last = expandedHistory.getLast();
        if (last > first) {
            return "rising";
        }
        if (last < first) {
            return "falling";
        }
        return "flat";
    }

    private String resolveChannelFit(String channel) {
        if ("apple_search_ads".equals(channel) || "google_play".equals(channel)) {
            return "app";
        }
        if ("google".equals(channel) || "meta".equals(channel)) {
            return "web";
        }
        return "both";
    }

    private BigDecimal valueAsBigDecimal(Object value) {
        if (value instanceof BigDecimal bigDecimal) {
            return bigDecimal;
        }
        if (value instanceof Number number) {
            return BigDecimal.valueOf(number.doubleValue()).setScale(4, RoundingMode.HALF_UP);
        }
        if (value instanceof String stringValue && !stringValue.isBlank()) {
            return new BigDecimal(stringValue);
        }
        return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
    }

    private boolean inWindow(OffsetDateTime value, SignalWindow window) {
        if (value == null) {
            return false;
        }
        return !value.isBefore(window.windowStart()) && !value.isAfter(window.windowEnd());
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

    private record ChannelMetrics(
            BigDecimal spend,
            long impressions,
            long clicks,
            long touchpoints,
            long attributedFundingCount,
            List<Integer> expandedHistory,
            Map<String, Object> trendPayload,
            Map<String, Object> auctionPayload,
            Map<String, Object> competitorPayload,
            Map<String, Object> funnelQualityPayload
    ) {
    }
}
