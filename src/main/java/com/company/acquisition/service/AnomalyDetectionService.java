package com.company.acquisition.service;

import com.company.acquisition.domain.alerts.AnomalyAlert;
import com.company.acquisition.domain.signals.KeywordMaster;
import com.company.acquisition.domain.signals.MarketSignal;
import com.company.acquisition.repository.AnomalyAlertRepository;
import com.company.acquisition.repository.KeywordMasterRepository;
import com.company.acquisition.repository.MarketSignalRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class AnomalyDetectionService {

    private final MarketSignalRepository marketSignalRepository;
    private final AnomalyAlertRepository anomalyAlertRepository;
    private final KeywordMasterRepository keywordMasterRepository;
    private final ObjectMapper objectMapper;
    private final double cpaThreshold;
    private final long conversionDropClicksThreshold;

    public AnomalyDetectionService(
            MarketSignalRepository marketSignalRepository,
            AnomalyAlertRepository anomalyAlertRepository,
            KeywordMasterRepository keywordMasterRepository,
            ObjectMapper objectMapper,
            @Value("${acquisition.alerts.cpa-threshold:4000}") double cpaThreshold,
            @Value("${acquisition.alerts.conversion-drop-clicks-threshold:50}") long conversionDropClicksThreshold
    ) {
        this.marketSignalRepository = marketSignalRepository;
        this.anomalyAlertRepository = anomalyAlertRepository;
        this.keywordMasterRepository = keywordMasterRepository;
        this.objectMapper = objectMapper;
        this.cpaThreshold = cpaThreshold;
        this.conversionDropClicksThreshold = conversionDropClicksThreshold;
    }

    public List<AnomalyAlert> detectAndPersistAlerts() {
        List<MarketSignal> signals = marketSignalRepository.findAll();
        List<AnomalyAlert> alerts = detectAlerts(signals);
        if (!alerts.isEmpty()) {
            anomalyAlertRepository.saveAll(alerts);
        }
        return alerts;
    }

    public List<AnomalyAlert> detectAlerts(List<MarketSignal> signals) {
        List<AnomalyAlert> alerts = new ArrayList<>();
        if (signals == null || signals.isEmpty()) {
            alerts.add(buildAlert(
                    "missing_market_signals",
                    "high",
                    "open",
                    null,
                    null,
                    "No market signals available for anomaly detection",
                    Map.of("reason", "no_signals_loaded")
            ));
            return alerts;
        }

        for (MarketSignal signal : signals) {
            if (!isKeywordTrendSignal(signal)) {
                continue;
            }
            KeywordMaster keywordMaster = keywordMasterRepository.findByKeywordId(signal.getKeywordId()).orElse(null);
            if (shouldSuppressAlert(keywordMaster)) {
                continue;
            }
            Map<String, Object> payload = readJsonMap(signal.getMetricsJson());
            int fundingCount = (int) Math.round(toDouble(payload.get("attributed_funding_count")));
            double effectiveCpa = fundingCount > 0 ? signal.getSpend().doubleValue() / fundingCount : signal.getSpend().doubleValue();

            if (effectiveCpa > cpaThreshold) {
                alerts.add(buildAlert(
                        "cpa_spike",
                        "high",
                        "open",
                        signal.getChannel(),
                        signal.getKeywordId(),
                        "CPA exceeded configured threshold",
                        Map.of(
                                "effective_cpa", effectiveCpa,
                                "threshold", cpaThreshold,
                                "funding_count", fundingCount
                        )
                ));
            }

            if (signal.getClicks() >= conversionDropClicksThreshold && fundingCount == 0) {
                alerts.add(buildAlert(
                        "conversion_drop",
                        "medium",
                        "open",
                        signal.getChannel(),
                        signal.getKeywordId(),
                        "Clicks remain high while attributed funding dropped to zero",
                        Map.of(
                                "clicks", signal.getClicks(),
                                "funding_count", fundingCount,
                                "threshold_clicks", conversionDropClicksThreshold
                        )
                ));
            }
        }
        return alerts.stream()
                .collect(java.util.stream.Collectors.toMap(
                        alert -> alert.getAlertType() + "::" + alert.getChannel() + "::" + alert.getKeywordId(),
                        alert -> alert,
                        (left, right) -> right,
                        java.util.LinkedHashMap::new
                ))
                .values()
                .stream()
                .toList();
    }

    private boolean shouldSuppressAlert(KeywordMaster keywordMaster) {
        if (keywordMaster == null) {
            return false;
        }
        if (!keywordMaster.isActive()) {
            return true;
        }
        return "negative_candidate".equalsIgnoreCase(String.valueOf(keywordMaster.getStatus()));
    }

    private AnomalyAlert buildAlert(
            String alertType,
            String severity,
            String status,
            String channel,
            String keywordId,
            String summary,
            Map<String, Object> details
    ) {
        AnomalyAlert alert = new AnomalyAlert();
        alert.setAlertType(alertType);
        alert.setSeverity(severity);
        alert.setStatus(status);
        alert.setChannel(channel);
        alert.setKeywordId(keywordId);
        alert.setSummary(summary);
        alert.setDetailsJson(writeJson(details));
        alert.setDetectedAt(OffsetDateTime.now());
        return alert;
    }

    private String writeJson(Map<String, Object> details) {
        try {
            return objectMapper.writeValueAsString(details);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to serialize anomaly details", exception);
        }
    }

    private Map<String, Object> readJsonMap(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to deserialize anomaly source payload", exception);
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
