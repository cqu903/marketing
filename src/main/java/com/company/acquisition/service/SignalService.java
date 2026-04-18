package com.company.acquisition.service;

import com.company.acquisition.domain.acquisition.AcquisitionTouchpoint;
import com.company.acquisition.repository.AcquisitionTouchpointRepository;
import com.company.acquisition.repository.AttributionBridgeRepository;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class SignalService {

    public record KeywordSignalResult(
            String channel,
            String keywordKey,
            Map<String, Object> payload,
            long touchpoints,
            long attributedFundingCount
    ) {
    }

    private final AcquisitionTouchpointRepository touchpointRepository;
    private final AttributionBridgeRepository attributionBridgeRepository;

    public SignalService(
            AcquisitionTouchpointRepository touchpointRepository,
            AttributionBridgeRepository attributionBridgeRepository
    ) {
        this.touchpointRepository = touchpointRepository;
        this.attributionBridgeRepository = attributionBridgeRepository;
    }

    public List<KeywordSignalResult> buildKeywordSignals() {
        List<AcquisitionTouchpoint> touchpoints = touchpointRepository.findAll();
        Map<String, Long> fundingByApplicationId = attributionBridgeRepository.findAll().stream()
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
                .map(entry -> toKeywordSignal(entry.getKey(), entry.getValue(), fundingByApplicationId))
                .toList();
    }

    public static String normalizeKeyword(String text) {
        if (text == null) {
            return "";
        }
        return text.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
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

    private KeywordSignalResult toKeywordSignal(
            String keywordKey,
            List<AcquisitionTouchpoint> touchpoints,
            Map<String, Long> fundingByApplicationId
    ) {
        List<Integer> history = java.util.stream.IntStream.rangeClosed(1, touchpoints.size())
                .boxed()
                .toList();
        Map<String, Object> payload = new HashMap<>(computeKeywordTrendSignal(keywordKey, history));
        long attributedFundingCount = touchpoints.stream()
                .map(AcquisitionTouchpoint::getApplicationId)
                .filter(java.util.Objects::nonNull)
                .mapToLong(applicationId -> fundingByApplicationId.getOrDefault(applicationId, 0L))
                .sum();
        payload.put("attributed_funding_count", Math.toIntExact(attributedFundingCount));

        return new KeywordSignalResult(
                touchpoints.getFirst().getChannel(),
                keywordKey,
                Map.copyOf(payload),
                touchpoints.size(),
                attributedFundingCount
        );
    }
}
