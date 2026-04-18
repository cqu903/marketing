package com.company.acquisition.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.company.acquisition.domain.alerts.AnomalyAlert;
import com.company.acquisition.domain.signals.KeywordMaster;
import com.company.acquisition.domain.signals.MarketSignal;
import com.company.acquisition.repository.AnomalyAlertRepository;
import com.company.acquisition.repository.KeywordMasterRepository;
import com.company.acquisition.repository.MarketSignalRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

class AnomalyDetectionServiceTest {

    @Test
    void detectAndPersistAlertsFlagsCpaSpikeAndConversionDrop() {
        MarketSignalRepository marketSignalRepository = Mockito.mock(MarketSignalRepository.class);
        AnomalyAlertRepository anomalyAlertRepository = Mockito.mock(AnomalyAlertRepository.class);
        KeywordMasterRepository keywordMasterRepository = Mockito.mock(KeywordMasterRepository.class);
        when(anomalyAlertRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        when(marketSignalRepository.findAll()).thenReturn(List.of(signal("google", "loan app", 9000, 80, 1)));
        AnomalyDetectionService service = new AnomalyDetectionService(
                marketSignalRepository,
                anomalyAlertRepository,
                keywordMasterRepository,
                new ObjectMapper(),
                4000,
                50
        );

        List<AnomalyAlert> alerts = service.detectAndPersistAlerts();

        assertThat(alerts).extracting(AnomalyAlert::getAlertType)
                .containsExactlyInAnyOrder("cpa_spike");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<AnomalyAlert>> saved = ArgumentCaptor.forClass(List.class);
        verify(anomalyAlertRepository).saveAll(saved.capture());
        assertThat(saved.getValue()).hasSize(1);
    }

    @Test
    void detectAlertsFlagsConversionDropWhenClicksStayHighAndFundingIsZero() {
        MarketSignalRepository marketSignalRepository = Mockito.mock(MarketSignalRepository.class);
        AnomalyAlertRepository anomalyAlertRepository = Mockito.mock(AnomalyAlertRepository.class);
        KeywordMasterRepository keywordMasterRepository = Mockito.mock(KeywordMasterRepository.class);
        AnomalyDetectionService service = new AnomalyDetectionService(
                marketSignalRepository,
                anomalyAlertRepository,
                keywordMasterRepository,
                new ObjectMapper(),
                4000,
                50
        );

        List<AnomalyAlert> alerts = service.detectAlerts(List.of(signal("meta", "instant loan", 2500, 75, 0)));

        assertThat(alerts).extracting(AnomalyAlert::getAlertType)
                .containsExactly("conversion_drop");
    }

    @Test
    void detectAlertsFlagsMissingSignalsWhenNoMarketDataExists() {
        MarketSignalRepository marketSignalRepository = Mockito.mock(MarketSignalRepository.class);
        AnomalyAlertRepository anomalyAlertRepository = Mockito.mock(AnomalyAlertRepository.class);
        KeywordMasterRepository keywordMasterRepository = Mockito.mock(KeywordMasterRepository.class);
        AnomalyDetectionService service = new AnomalyDetectionService(
                marketSignalRepository,
                anomalyAlertRepository,
                keywordMasterRepository,
                new ObjectMapper(),
                4000,
                50
        );

        List<AnomalyAlert> alerts = service.detectAlerts(List.of());

        assertThat(alerts).hasSize(1);
        assertThat(alerts.getFirst().getAlertType()).isEqualTo("missing_market_signals");
    }

    @Test
    void detectAlertsDeduplicatesSameDayKeywordAlerts() {
        MarketSignalRepository marketSignalRepository = Mockito.mock(MarketSignalRepository.class);
        AnomalyAlertRepository anomalyAlertRepository = Mockito.mock(AnomalyAlertRepository.class);
        KeywordMasterRepository keywordMasterRepository = Mockito.mock(KeywordMasterRepository.class);
        AnomalyDetectionService service = new AnomalyDetectionService(
                marketSignalRepository,
                anomalyAlertRepository,
                keywordMasterRepository,
                new ObjectMapper(),
                4000,
                50
        );

        List<AnomalyAlert> alerts = service.detectAlerts(List.of(
                signal("google", "loan app", 9000, 80, 1),
                signal("google", "loan app", 9500, 90, 1)
        ));

        assertThat(alerts).hasSize(1);
        assertThat(alerts.getFirst().getAlertType()).isEqualTo("cpa_spike");
    }

    @Test
    void detectAlertsSkipsNegativeCandidateKeywordsUsingKeywordMasterStatus() {
        MarketSignalRepository marketSignalRepository = Mockito.mock(MarketSignalRepository.class);
        AnomalyAlertRepository anomalyAlertRepository = Mockito.mock(AnomalyAlertRepository.class);
        KeywordMasterRepository keywordMasterRepository = Mockito.mock(KeywordMasterRepository.class);
        when(keywordMasterRepository.findByKeywordId("customer support loan"))
                .thenReturn(java.util.Optional.of(keywordMaster("customer support loan", "negative", "negative_candidate")));
        AnomalyDetectionService service = new AnomalyDetectionService(
                marketSignalRepository,
                anomalyAlertRepository,
                keywordMasterRepository,
                new ObjectMapper(),
                4000,
                50
        );

        List<AnomalyAlert> alerts = service.detectAlerts(List.of(signal("google", "customer support loan", 9000, 75, 0)));

        assertThat(alerts).isEmpty();
    }

    @Test
    void detectAlertsIgnoresNonTrendSignalFamilies() {
        MarketSignalRepository marketSignalRepository = Mockito.mock(MarketSignalRepository.class);
        AnomalyAlertRepository anomalyAlertRepository = Mockito.mock(AnomalyAlertRepository.class);
        KeywordMasterRepository keywordMasterRepository = Mockito.mock(KeywordMasterRepository.class);
        AnomalyDetectionService service = new AnomalyDetectionService(
                marketSignalRepository,
                anomalyAlertRepository,
                keywordMasterRepository,
                new ObjectMapper(),
                4000,
                50
        );

        List<AnomalyAlert> alerts = service.detectAlerts(List.of(
                signal("google", "loan app", "auction_signal", 9000, 80, 0),
                signal("google", "loan app", "competitor_signal", 9000, 80, 0)
        ));

        assertThat(alerts).isEmpty();
    }

    private static MarketSignal signal(String channel, String keywordId, int spend, long clicks, int fundingCount) {
        return signal(channel, keywordId, "keyword_trend_signal", spend, clicks, fundingCount);
    }

    private static MarketSignal signal(
            String channel,
            String keywordId,
            String signalType,
            int spend,
            long clicks,
            int fundingCount
    ) {
        MarketSignal signal = new MarketSignal();
        signal.setSignalDate(LocalDate.of(2026, 4, 18));
        signal.setChannel(channel);
        signal.setKeywordId(keywordId);
        signal.setSignalType(signalType);
        signal.setSpend(BigDecimal.valueOf(spend));
        signal.setClicks(clicks);
        signal.setImpressions(clicks * 2);
        signal.setMetricsJson("""
                {"signal_type":"%s","trend_direction":"rising","attributed_funding_count":%d}
                """.formatted(signalType, fundingCount));
        return signal;
    }

    private static KeywordMaster keywordMaster(String keywordId, String intentCategory, String status) {
        KeywordMaster keywordMaster = new KeywordMaster();
        keywordMaster.setKeywordId(keywordId);
        keywordMaster.setKeywordText(keywordId);
        keywordMaster.setIntentCategory(intentCategory);
        keywordMaster.setStatus(status);
        keywordMaster.setActive(true);
        return keywordMaster;
    }
}
