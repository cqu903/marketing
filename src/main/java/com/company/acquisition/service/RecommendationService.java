package com.company.acquisition.service;

import com.company.acquisition.domain.signals.KeywordMaster;
import com.company.acquisition.domain.signals.MarketSignal;
import com.company.acquisition.repository.KeywordMasterRepository;
import com.company.acquisition.repository.MarketSignalRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;

@Service
public class RecommendationService {

    public record RecommendationResult(
            String recommendationId,
            LocalDate recommendationDate,
            String status,
            double confidenceScore,
            String channel,
            String keyword,
            String actionType,
            Map<String, Object> recommendedRange,
            List<String> reasonCodes,
            Map<String, Object> evidenceSnapshot,
            String riskNote
    ) {
    }

    private final MarketSignalRepository marketSignalRepository;
    private final KeywordMasterRepository keywordMasterRepository;
    private final ObjectMapper objectMapper;
    private final double cpaCeiling;
    private final double dailyBudgetCap;
    private final double monthlyBudgetCap;
    private final boolean competitorEnabled;

    @Autowired
    public RecommendationService(
            MarketSignalRepository marketSignalRepository,
            KeywordMasterRepository keywordMasterRepository,
            ObjectMapper objectMapper,
            @Value("${acquisition.recommendations.cpa-ceiling:4000}") double cpaCeiling,
            @Value("${acquisition.recommendations.daily-budget-cap:10000}") double dailyBudgetCap,
            @Value("${acquisition.recommendations.monthly-budget-cap:50000}") double monthlyBudgetCap,
            @Value("${acquisition.recommendations.competitor-enabled:false}") boolean competitorEnabled
    ) {
        this.marketSignalRepository = marketSignalRepository;
        this.keywordMasterRepository = keywordMasterRepository;
        this.objectMapper = objectMapper;
        this.cpaCeiling = cpaCeiling;
        this.dailyBudgetCap = dailyBudgetCap;
        this.monthlyBudgetCap = monthlyBudgetCap;
        this.competitorEnabled = competitorEnabled;
    }

    public RecommendationService(
            MarketSignalRepository marketSignalRepository,
            KeywordMasterRepository keywordMasterRepository,
            ObjectMapper objectMapper
    ) {
        this(marketSignalRepository, keywordMasterRepository, objectMapper, 4000.0, 10000.0, 50000.0, false);
    }

    public List<RecommendationResult> generateDailyRecommendations() {
        List<MarketSignal> todaysSignals = marketSignalRepository.findAll().stream()
                .filter(signal -> LocalDate.now().equals(signal.getSignalDate()))
                .toList();

        Map<String, Double> dailySpendByChannel = computeChannelSpend(
                todaysSignals.stream()
                        .filter(signal -> "decision_support_signal".equals(resolveSignalType(signal)))
                        .toList()
        );
        Map<String, Double> monthlySpendByChannel = computeChannelSpend(
                marketSignalRepository.findAll().stream()
                        .filter(signal -> signal.getSignalDate() != null && LocalDate.now().getMonth().equals(signal.getSignalDate().getMonth()))
                        .filter(signal -> "decision_support_signal".equals(resolveSignalType(signal)))
                        .toList()
        );
        Map<String, List<MarketSignal>> crossChannelSignalsByKeyword = todaysSignals.stream()
                .filter(signal -> "channel_comparison_signal".equals(resolveSignalType(signal)))
                .collect(java.util.stream.Collectors.groupingBy(
                        MarketSignal::getKeywordId,
                        LinkedHashMap::new,
                        java.util.stream.Collectors.toList()
                ));

        return todaysSignals.stream()
                .filter(signal -> !"cross_channel".equals(signal.getChannel()))
                .collect(java.util.stream.Collectors.toMap(
                        signal -> signal.getChannel() + "::" + signal.getKeywordId(),
                        signal -> {
                            List<MarketSignal> groupedSignals = new ArrayList<>();
                            groupedSignals.add(signal);
                            return groupedSignals;
                        },
                        (left, right) -> {
                            left.addAll(right);
                            return left;
                        },
                        LinkedHashMap::new
                ))
                .values()
                .stream()
                .map(signals -> withCrossChannelSignals(signals, crossChannelSignalsByKeyword))
                .map(signals -> toRecommendation(signals, dailySpendByChannel, monthlySpendByChannel))
                .filter(Objects::nonNull)
                .toList();
    }

    public static RecommendationResult generateRecommendation(
            String channel,
            String keyword,
            ScoringService.ScoreResult score,
            Map<String, Object> signals
    ) {
        String actionType = resolveActionType(channel, score, signals);

        Map<String, Object> recommendedRange = switch (actionType) {
            case "raise_bid" -> resolveWebBidRange(channel);
            case "scale_app_bid" -> Map.of("min", 1.10, "max", 1.25, "unit", "multiplier");
            default -> Map.of("min", 1.00, "max", 1.00, "unit", "multiplier");
        };

        List<String> reasonCodes = new ArrayList<>();
        reasonCodes.add("rising".equals(signals.get("trend_direction")) ? "trend_rising" : "trend_flat");
        if (isCurrentChannelFlagged(signals, "channels_overheated", channel)) {
            reasonCodes.add("channel_overheated");
        }
        if (isCurrentChannelFlagged(signals, "channels_with_room", channel)) {
            reasonCodes.add("channel_with_room");
        }
        String riskNote = resolveRiskNote(score, signals);

        return new RecommendationResult(
                buildRecommendationId(channel, keyword, actionType, signals),
                LocalDate.now(),
                "generated",
                score.final_score(),
                channel,
                keyword,
                actionType,
                recommendedRange,
                reasonCodes,
                signals,
                riskNote
        );
    }

    private RecommendationResult toRecommendation(
            List<MarketSignal> signals,
            Map<String, Double> dailySpendByChannel,
            Map<String, Double> monthlySpendByChannel
    ) {
        MarketSignal decisionSignal = selectDecisionSignal(signals);
        if (decisionSignal == null) {
            return null;
        }

        Map<String, Map<String, Object>> payloadsByType = new LinkedHashMap<>();
        for (MarketSignal signal : signals) {
            payloadsByType.put(resolveSignalType(signal), readJsonMap(signal.getMetricsJson()));
        }

        Map<String, Object> payload = new LinkedHashMap<>(
                payloadsByType.getOrDefault(resolveSignalType(decisionSignal), Map.of())
        );
        mergeIfAbsent(payload, payloadsByType.get("keyword_trend_signal"));
        mergeIfAbsent(payload, payloadsByType.get("auction_signal"));
        mergeIfAbsent(payload, payloadsByType.get("funnel_quality_signal"));
        mergeIfAbsent(payload, payloadsByType.get("channel_comparison_signal"));

        KeywordMaster keywordMaster = keywordMasterRepository.findByKeywordId(decisionSignal.getKeywordId()).orElse(null);
        String keywordClass = keywordMaster == null || keywordMaster.getIntentCategory() == null
                ? "generic"
                : keywordMaster.getIntentCategory();
        String keywordStatus = keywordMaster == null || keywordMaster.getStatus() == null || keywordMaster.getStatus().isBlank()
                ? defaultStatusForClass(keywordClass)
                : keywordMaster.getStatus();
        boolean keywordActive = keywordMaster == null || keywordMaster.isActive();

        double fundingCount = toDouble(firstNonNull(
                payload.get("funding_count"),
                payload.get("attributed_funding_count")
        ));
        double trendScore = switch (String.valueOf(firstNonNull(payload.get("demand_trajectory"), payload.get("trend_direction")))) {
            case "rising", "accelerating" -> 0.9;
            case "stable" -> 0.6;
            default -> 0.4;
        };
        double competitionScore = switch (String.valueOf(firstNonNull(payload.get("share_opportunity"), payload.get("competition_pressure")))) {
            case "high", "medium" -> 0.7;
            case "low" -> 0.3;
            default -> fundingCount > 0 ? 0.7 : 0.3;
        };
        double registrationScore = boundedRate(payload.get("registration_rate"), decisionSignal.getClicks() > 0 ? 0.7 : 0.2);
        double applicationScore = boundedRate(payload.get("application_rate"), decisionSignal.getImpressions() > 0 ? 0.6 : 0.2);
        double approvalScore = boundedRate(payload.get("approval_pass_rate"), fundingCount > 0 ? 0.6 : 0.2);
        double fundingScore = boundedRate(payload.get("funding_rate"), fundingCount > 0 ? 0.8 : 0.2);
        if (isCurrentChannelFlagged(payload, "channels_overheated", decisionSignal.getChannel())) {
            competitionScore = Math.min(competitionScore, 0.1);
        }
        if (isCurrentChannelFlagged(payload, "channels_with_room", decisionSignal.getChannel())) {
            competitionScore = Math.max(competitionScore, 0.85);
        }
        double predictedCpa = resolvePredictedCpa(decisionSignal, fundingCount);
        double dailyBudgetSpent = dailySpendByChannel.getOrDefault(decisionSignal.getChannel(), decisionSignal.getSpend().doubleValue());
        double monthlyBudgetSpent = monthlySpendByChannel.getOrDefault(decisionSignal.getChannel(), decisionSignal.getSpend().doubleValue());
        ScoringService.ScoreResult score = ScoringService.scoreKeywordOpportunity(
                Map.of(
                        "registration", registrationScore,
                        "application", applicationScore,
                        "approval", approvalScore,
                        "funding", fundingScore
                ),
                Map.of(
                        "trend", trendScore,
                        "competition", competitionScore
                ),
                Map.ofEntries(
                        Map.entry("predicted_cpa", predictedCpa),
                        Map.entry("cpa_ceiling", cpaCeiling),
                        Map.entry("daily_budget_spent", dailyBudgetSpent),
                        Map.entry("daily_budget_cap", dailyBudgetCap),
                        Map.entry("monthly_budget_spent", monthlyBudgetSpent),
                        Map.entry("monthly_budget_cap", monthlyBudgetCap),
                        Map.entry("keyword_class_competitor", "competitor".equals(keywordClass) ? 1.0 : 0.0),
                        Map.entry("competitor_enabled", competitorEnabled ? 1.0 : 0.0),
                        Map.entry("keyword_class_brand", "brand".equals(keywordClass) ? 1.0 : 0.0),
                        Map.entry("keyword_status_negative_candidate", "negative_candidate".equals(keywordStatus) ? 1.0 : 0.0),
                        Map.entry("keyword_active", keywordActive ? 1.0 : 0.0),
                        Map.entry("channel_overheated", isCurrentChannelFlagged(payload, "channels_overheated", decisionSignal.getChannel()) ? 1.0 : 0.0)
                )
        );

        Map<String, Object> enrichedPayload = new java.util.LinkedHashMap<>(payload);
        enrichedPayload.put("keyword_class", keywordClass);
        enrichedPayload.put("keyword_status", keywordStatus);
        enrichedPayload.put("keyword_active", keywordActive);
        enrichedPayload.put("channel", decisionSignal.getChannel());
        enrichedPayload.put("signal_date", decisionSignal.getSignalDate().toString());
        enrichedPayload.put("spend", decisionSignal.getSpend());
        if (decisionSignal.getSnapshotVersion() != null) {
            enrichedPayload.put("snapshot_version", decisionSignal.getSnapshotVersion());
        }
        enrichedPayload.put("signal_type", resolveSignalType(decisionSignal));
        enrichedPayload.put("daily_budget_spent", dailyBudgetSpent);
        enrichedPayload.put("daily_budget_cap", dailyBudgetCap);
        enrichedPayload.put("monthly_budget_spent", monthlyBudgetSpent);
        enrichedPayload.put("monthly_budget_cap", monthlyBudgetCap);
        enrichedPayload.put("predicted_cpa", predictedCpa);
        enrichedPayload.put("cpa_ceiling", cpaCeiling);

        return generateRecommendation(decisionSignal.getChannel(), decisionSignal.getKeywordId(), score, Map.copyOf(enrichedPayload));
    }

    private static String resolveActionType(
            String channel,
            ScoringService.ScoreResult score,
            Map<String, Object> signals
    ) {
        if (!score.eligible()) {
            return "watch";
        }
        if ("negative_candidate".equals(String.valueOf(signals.get("keyword_status")))) {
            return "watch";
        }
        if ("false".equals(String.valueOf(signals.get("keyword_active")))
                || Boolean.FALSE.equals(signals.get("keyword_active"))) {
            return "watch";
        }
        if ("brand".equals(String.valueOf(signals.get("keyword_class")))) {
            return "watch";
        }
        if (isCurrentChannelFlagged(signals, "channels_overheated", channel)) {
            return "watch";
        }
        if ("apple_search_ads".equals(channel) || "google_play".equals(channel)) {
            return score.final_score() >= 0.45 ? "scale_app_bid" : "watch";
        }
        if ("meta".equals(channel)) {
            return score.final_score() >= 0.50 ? "raise_bid" : "watch";
        }
        return score.final_score() >= 0.40 ? "raise_bid" : "watch";
    }

    private static Map<String, Object> resolveWebBidRange(String channel) {
        if ("meta".equals(channel)) {
            return Map.of("min", 1.03, "max", 1.10, "unit", "multiplier");
        }
        return Map.of("min", 1.05, "max", 1.15, "unit", "multiplier");
    }

    private static String resolveRiskNote(ScoringService.ScoreResult score, Map<String, Object> signals) {
        if ("negative_candidate".equals(String.valueOf(signals.get("keyword_status")))) {
            return "negative_keyword_candidate";
        }
        if ("false".equals(String.valueOf(signals.get("keyword_active")))
                || Boolean.FALSE.equals(signals.get("keyword_active"))) {
            return "inactive_keyword_master";
        }
        if (isCurrentChannelFlagged(signals, "channels_overheated", String.valueOf(signals.get("channel")))) {
            return "cross_channel_overheated";
        }
        return score.eligible() ? "watch_cpa_drift" : "guardrail_blocked";
    }

    private static String defaultStatusForClass(String keywordClass) {
        return switch (keywordClass) {
            case "brand", "defense", "competitor" -> "watchlist";
            case "negative" -> "negative_candidate";
            default -> "priority";
        };
    }

    private Map<String, Object> readJsonMap(String value) {
        try {
            return objectMapper.readValue(value, new TypeReference<>() {});
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to deserialize market signal payload", exception);
        }
    }

    private double toDouble(Object value) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        if (value instanceof String stringValue) {
            return Double.parseDouble(stringValue);
        }
        return 0.0;
    }

    private double boundedRate(Object value, double fallback) {
        double resolved = toDouble(value);
        if (resolved <= 0.0) {
            return fallback;
        }
        return Math.max(0.0, Math.min(1.0, resolved));
    }

    private double resolvePredictedCpa(MarketSignal signal, double fundingCount) {
        if (fundingCount <= 0.0) {
            return signal.getSpend().doubleValue();
        }
        return signal.getSpend().doubleValue() / fundingCount;
    }

    private MarketSignal selectDecisionSignal(List<MarketSignal> signals) {
        return signals.stream()
                .filter(signal -> "decision_support_signal".equals(resolveSignalType(signal)))
                .findFirst()
                .or(() -> signals.stream().filter(signal -> "keyword_trend_signal".equals(resolveSignalType(signal))).findFirst())
                .orElse(null);
    }

    private void mergeIfAbsent(Map<String, Object> target, Map<String, Object> source) {
        if (source == null) {
            return;
        }
        source.forEach(target::putIfAbsent);
    }

    private Object firstNonNull(Object first, Object second) {
        return first != null ? first : second;
    }

    private List<MarketSignal> withCrossChannelSignals(
            List<MarketSignal> signals,
            Map<String, List<MarketSignal>> crossChannelSignalsByKeyword
    ) {
        if (signals.isEmpty()) {
            return signals;
        }
        List<MarketSignal> combined = new ArrayList<>(signals);
        combined.addAll(crossChannelSignalsByKeyword.getOrDefault(signals.getFirst().getKeywordId(), List.of()));
        return combined;
    }

    private Map<String, Double> computeChannelSpend(List<MarketSignal> signals) {
        Map<String, Double> totals = new HashMap<>();
        for (MarketSignal signal : signals) {
            totals.merge(signal.getChannel(), signal.getSpend().doubleValue(), Double::sum);
        }
        return totals;
    }

    private static boolean isCurrentChannelFlagged(Map<String, Object> signals, String key, String channel) {
        if (channel == null || channel.isBlank()) {
            return false;
        }
        Object rawValue = signals.get(key);
        if (rawValue instanceof List<?> values) {
            return values.stream().map(String::valueOf).anyMatch(channel::equals);
        }
        return false;
    }

    private static String buildRecommendationId(
            String channel,
            String keyword,
            String actionType,
            Map<String, Object> signals
    ) {
        String signalDate = String.valueOf(signals.getOrDefault("signal_date", LocalDate.now().toString()));
        String snapshotVersion = String.valueOf(signals.getOrDefault("snapshot_version", signalDate));
        String seed = String.join("|", snapshotVersion, signalDate, channel, keyword, actionType);
        return "rec_" + sha256(seed).substring(0, 32);
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder builder = new StringBuilder(bytes.length * 2);
            for (byte current : bytes) {
                builder.append(String.format("%02x", current));
            }
            return builder.toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 not available", exception);
        }
    }

    private String resolveSignalType(MarketSignal signal) {
        if (signal.getSignalType() != null && !signal.getSignalType().isBlank()) {
            return signal.getSignalType();
        }
        Object payloadSignalType = readJsonMap(signal.getMetricsJson()).get("signal_type");
        if (payloadSignalType == null) {
            return "keyword_trend_signal";
        }
        return String.valueOf(payloadSignalType);
    }
}
