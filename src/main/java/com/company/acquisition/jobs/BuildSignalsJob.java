package com.company.acquisition.jobs;

import com.company.acquisition.domain.signals.MarketSignal;
import com.company.acquisition.repository.MarketSignalRepository;
import com.company.acquisition.service.JobRunService;
import com.company.acquisition.service.KeywordMasterService;
import com.company.acquisition.service.SignalService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class BuildSignalsJob {

    private static volatile Map<String, Object> latestSignalSnapshot = Map.of();
    private final MarketSignalRepository marketSignalRepository;
    private final SignalService signalService;
    private final KeywordMasterService keywordMasterService;
    private final JobRunService jobRunService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    public BuildSignalsJob(
            MarketSignalRepository marketSignalRepository,
            SignalService signalService,
            KeywordMasterService keywordMasterService,
            JobRunService jobRunService
    ) {
        this.marketSignalRepository = marketSignalRepository;
        this.signalService = signalService;
        this.keywordMasterService = keywordMasterService;
        this.jobRunService = jobRunService;
    }

    public BuildSignalsJob(
            MarketSignalRepository marketSignalRepository,
            SignalService signalService
    ) {
        this(marketSignalRepository, signalService, null, null);
    }

    public BuildSignalsJob(
            MarketSignalRepository marketSignalRepository,
            SignalService signalService,
            KeywordMasterService keywordMasterService
    ) {
        this(marketSignalRepository, signalService, keywordMasterService, null);
    }

    @Scheduled(cron = "${acquisition.signals.cron:0 0 * * * *}")
    public void buildSignals() {
        if (keywordMasterService != null) {
            keywordMasterService.refreshFromTouchpoints();
        }
        OffsetDateTime windowEnd = OffsetDateTime.now().withNano(0);
        OffsetDateTime windowStart = windowEnd.minusDays(6).toLocalDate().atStartOfDay().atOffset(windowEnd.getOffset());
        String snapshotVersion = windowStart.toLocalDate() + "_" + windowEnd.toLocalDate();
        SignalService.SignalWindow signalWindow = new SignalService.SignalWindow(windowStart, windowEnd, snapshotVersion);
        List<SignalService.KeywordSignalResult> signals = signalService.buildKeywordSignals(signalWindow);
        latestSignalSnapshot = signals.stream()
                .filter(signal -> "decision_support_signal".equals(signal.signalType()))
                .collect(Collectors.toMap(
                        signal -> signal.channel() + "::" + signal.keywordKey(),
                        SignalService.KeywordSignalResult::payload,
                        (left, right) -> right,
                        java.util.LinkedHashMap::new
                ));

        if (!signals.isEmpty()) {
            marketSignalRepository.saveAll(signals.stream()
                    .map(this::toEntity)
                    .toList());
        }
        if (jobRunService != null) {
            jobRunService.recordSuccess("build-signals", signals.size(), Map.of("snapshotSize", latestSignalSnapshot.size()));
        }
    }

    public static Map<String, Object> latestSignalSnapshot() {
        return latestSignalSnapshot;
    }

    private MarketSignal toEntity(SignalService.KeywordSignalResult signal) {
        MarketSignal marketSignal = new MarketSignal();
        marketSignal.setSignalDate(LocalDate.now());
        marketSignal.setChannel(signal.channel());
        marketSignal.setSignalType(signal.signalType());
        marketSignal.setSignalScope(signal.signalScope());
        marketSignal.setKeywordId(signal.keywordKey());
        marketSignal.setSpend(signal.spend());
        marketSignal.setImpressions(signal.impressions());
        marketSignal.setClicks(signal.clicks());
        marketSignal.setClickThroughRate(resolveClickThroughRate(signal));
        marketSignal.setAverageCpc(resolveAverageCpc(signal));
        marketSignal.setSnapshotVersion(signal.snapshotVersion());
        marketSignal.setWindowStart(signal.windowStart());
        marketSignal.setWindowEnd(signal.windowEnd());
        marketSignal.setMetricsJson(writeJson(signal.payload()));
        return marketSignal;
    }

    private java.math.BigDecimal resolveClickThroughRate(SignalService.KeywordSignalResult signal) {
        Object value = signal.payload().get("click_through_rate");
        if (value instanceof java.math.BigDecimal decimalValue) {
            return decimalValue;
        }
        if (value instanceof Number numberValue) {
            return java.math.BigDecimal.valueOf(numberValue.doubleValue());
        }
        if (signal.impressions() <= 0) {
            return null;
        }
        return java.math.BigDecimal.valueOf(signal.clicks())
                .divide(java.math.BigDecimal.valueOf(signal.impressions()), 6, java.math.RoundingMode.HALF_UP);
    }

    private java.math.BigDecimal resolveAverageCpc(SignalService.KeywordSignalResult signal) {
        Object value = signal.payload().get("average_cpc");
        if (value instanceof java.math.BigDecimal decimalValue) {
            return decimalValue;
        }
        if (value instanceof Number numberValue) {
            return java.math.BigDecimal.valueOf(numberValue.doubleValue());
        }
        if (signal.clicks() <= 0) {
            return null;
        }
        return signal.spend().divide(java.math.BigDecimal.valueOf(signal.clicks()), 6, java.math.RoundingMode.HALF_UP);
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to serialize signal payload", exception);
        }
    }
}
