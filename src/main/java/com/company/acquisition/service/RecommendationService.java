package com.company.acquisition.service;

import com.company.acquisition.domain.signals.KeywordMaster;
import com.company.acquisition.domain.signals.MarketSignal;
import com.company.acquisition.repository.KeywordMasterRepository;
import com.company.acquisition.repository.MarketSignalRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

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

    public RecommendationService(
            MarketSignalRepository marketSignalRepository,
            KeywordMasterRepository keywordMasterRepository,
            ObjectMapper objectMapper
    ) {
        this.marketSignalRepository = marketSignalRepository;
        this.keywordMasterRepository = keywordMasterRepository;
        this.objectMapper = objectMapper;
    }

    public List<RecommendationResult> generateDailyRecommendations() {
        return marketSignalRepository.findAll().stream()
                .filter(signal -> LocalDate.now().equals(signal.getSignalDate()))
                .filter(this::isKeywordTrendSignal)
                .collect(java.util.stream.Collectors.toMap(
                        signal -> signal.getChannel() + "::" + signal.getKeywordId(),
                        signal -> signal,
                        this::preferHigherFundingSignal,
                        java.util.LinkedHashMap::new
                ))
                .values()
                .stream()
                .map(this::toRecommendation)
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

        List<String> reasonCodes = "rising".equals(signals.get("trend_direction"))
                ? List.of("trend_rising")
                : List.of("trend_flat");
        String riskNote = resolveRiskNote(score, signals);

        return new RecommendationResult(
                UUID.randomUUID().toString(),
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

    private RecommendationResult toRecommendation(MarketSignal signal) {
        Map<String, Object> payload = readJsonMap(signal.getMetricsJson());
        KeywordMaster keywordMaster = keywordMasterRepository.findByKeywordId(signal.getKeywordId()).orElse(null);
        String keywordClass = keywordMaster == null || keywordMaster.getIntentCategory() == null
                ? "generic"
                : keywordMaster.getIntentCategory();
        String keywordStatus = keywordMaster == null || keywordMaster.getStatus() == null || keywordMaster.getStatus().isBlank()
                ? defaultStatusForClass(keywordClass)
                : keywordMaster.getStatus();
        boolean keywordActive = keywordMaster == null || keywordMaster.isActive();

        double fundingCount = toDouble(payload.get("attributed_funding_count"));
        double trendScore = "rising".equals(payload.get("trend_direction")) ? 0.9 : 0.4;
        double competitionScore = fundingCount > 0 ? 0.7 : 0.3;
        double approvalScore = fundingCount > 0 ? 0.6 : 0.2;
        double fundingScore = fundingCount > 0 ? 0.8 : 0.2;
        ScoringService.ScoreResult score = ScoringService.scoreKeywordOpportunity(
                Map.of(
                        "registration", signal.getClicks() > 0 ? 0.7 : 0.2,
                        "application", signal.getImpressions() > 0 ? 0.6 : 0.2,
                        "approval", approvalScore,
                        "funding", fundingScore
                ),
                Map.of(
                        "trend", trendScore,
                        "competition", competitionScore
                ),
                Map.ofEntries(
                        Map.entry("predicted_cpa", fundingCount > 0 ? 3200.0 : 5200.0),
                        Map.entry("cpa_ceiling", 4000.0),
                        Map.entry("daily_budget_spent", signal.getSpend().doubleValue()),
                        Map.entry("daily_budget_cap", 10000.0),
                        Map.entry("monthly_budget_spent", signal.getSpend().doubleValue() * 3),
                        Map.entry("monthly_budget_cap", 50000.0),
                        Map.entry("keyword_class_competitor", "competitor".equals(keywordClass) ? 1.0 : 0.0),
                        Map.entry("competitor_enabled", 0.0),
                        Map.entry("keyword_class_brand", "brand".equals(keywordClass) ? 1.0 : 0.0),
                        Map.entry("keyword_status_negative_candidate", "negative_candidate".equals(keywordStatus) ? 1.0 : 0.0),
                        Map.entry("keyword_active", keywordActive ? 1.0 : 0.0)
                )
        );

        Map<String, Object> enrichedPayload = new java.util.LinkedHashMap<>(payload);
        enrichedPayload.put("keyword_class", keywordClass);
        enrichedPayload.put("keyword_status", keywordStatus);
        enrichedPayload.put("keyword_active", keywordActive);
        enrichedPayload.put("signal_date", signal.getSignalDate().toString());
        enrichedPayload.put("spend", signal.getSpend());

        return generateRecommendation(signal.getChannel(), signal.getKeywordId(), score, Map.copyOf(enrichedPayload));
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

    private MarketSignal preferHigherFundingSignal(MarketSignal left, MarketSignal right) {
        double leftFunding = toDouble(readJsonMap(left.getMetricsJson()).get("attributed_funding_count"));
        double rightFunding = toDouble(readJsonMap(right.getMetricsJson()).get("attributed_funding_count"));
        return rightFunding >= leftFunding ? right : left;
    }

    private boolean isKeywordTrendSignal(MarketSignal signal) {
        if (signal.getSignalType() != null && !signal.getSignalType().isBlank()) {
            return "keyword_trend_signal".equals(signal.getSignalType());
        }
        Object payloadSignalType = readJsonMap(signal.getMetricsJson()).get("signal_type");
        if (payloadSignalType == null) {
            return true;
        }
        return "keyword_trend_signal".equals(String.valueOf(payloadSignalType));
    }
}
