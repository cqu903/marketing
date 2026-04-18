package com.company.acquisition.api;

import com.company.acquisition.api.dto.AnomalyAlertResponse;
import com.company.acquisition.domain.alerts.AnomalyAlert;
import com.company.acquisition.repository.AnomalyAlertRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AnomalyAlertController {

    private final AnomalyAlertRepository anomalyAlertRepository;
    private final ObjectMapper objectMapper;

    public AnomalyAlertController(
            AnomalyAlertRepository anomalyAlertRepository,
            ObjectMapper objectMapper
    ) {
        this.anomalyAlertRepository = anomalyAlertRepository;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/anomalies")
    public AnomalyAlertResponse listAlerts(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String alertType
    ) {
        List<AnomalyAlert> alerts = status == null || status.isBlank()
                ? anomalyAlertRepository.findAll()
                : anomalyAlertRepository.findAllByStatusOrderByDetectedAtDesc(status);

        return new AnomalyAlertResponse(alerts.stream()
                .filter(alert -> severity == null || severity.isBlank() || severity.equalsIgnoreCase(alert.getSeverity()))
                .filter(alert -> alertType == null || alertType.isBlank() || alertType.equalsIgnoreCase(alert.getAlertType()))
                .map(this::toItem)
                .toList());
    }

    private AnomalyAlertResponse.Item toItem(AnomalyAlert alert) {
        return new AnomalyAlertResponse.Item(
                alert.getId(),
                alert.getAlertType(),
                alert.getSeverity(),
                alert.getStatus(),
                alert.getChannel(),
                alert.getKeywordId(),
                alert.getSummary(),
                readJsonMap(alert.getDetailsJson()),
                alert.getDetectedAt()
        );
    }

    private Map<String, Object> readJsonMap(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to deserialize anomaly alert details", exception);
        }
    }
}
