package com.company.acquisition.jobs;

import com.company.acquisition.domain.signals.MarketSignal;
import com.company.acquisition.repository.MarketSignalRepository;
import com.company.acquisition.service.SignalService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class BuildSignalsJob {

    private static volatile Map<String, Object> latestSignalSnapshot = Map.of();
    private final MarketSignalRepository marketSignalRepository;
    private final ObjectMapper objectMapper;

    public BuildSignalsJob(
            MarketSignalRepository marketSignalRepository,
            ObjectMapper objectMapper
    ) {
        this.marketSignalRepository = marketSignalRepository;
        this.objectMapper = objectMapper;
    }

    @Scheduled(cron = "${acquisition.signals.cron:0 0 * * * *}")
    public void buildSignals() {
        latestSignalSnapshot = Map.of(
                "keyword_trend_signal", SignalService.computeKeywordTrendSignal("loan app", List.of(100, 120, 130)),
                "competitor_signal", SignalService.computeCompetitorSignal(
                        "competitor_x",
                        List.of("loan app", "instant loan")
                )
        );
        marketSignalRepository.saveAll(List.of(
                toEntity("keyword_trend_signal", "loan app", latestSignalSnapshot.get("keyword_trend_signal")),
                toEntity("competitor_signal", "competitor_x", latestSignalSnapshot.get("competitor_signal"))
        ));
    }

    public static Map<String, Object> latestSignalSnapshot() {
        return latestSignalSnapshot;
    }

    private MarketSignal toEntity(String channel, String keywordId, Object signalPayload) {
        MarketSignal marketSignal = new MarketSignal();
        marketSignal.setSignalDate(LocalDate.now());
        marketSignal.setChannel(channel);
        marketSignal.setKeywordId(keywordId);
        marketSignal.setSpend(BigDecimal.ZERO);
        marketSignal.setImpressions(0L);
        marketSignal.setClicks(0L);
        marketSignal.setMetricsJson(writeJson(signalPayload));
        return marketSignal;
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to serialize signal payload", exception);
        }
    }
}
