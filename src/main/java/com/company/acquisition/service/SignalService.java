package com.company.acquisition.service;

import java.util.HashMap;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class SignalService {

    private SignalService() {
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
}
