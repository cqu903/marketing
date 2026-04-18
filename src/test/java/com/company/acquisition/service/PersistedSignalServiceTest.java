package com.company.acquisition.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.company.acquisition.domain.acquisition.AcquisitionTouchpoint;
import com.company.acquisition.domain.acquisition.AttributionBridge;
import com.company.acquisition.repository.AcquisitionTouchpointRepository;
import com.company.acquisition.repository.AttributionBridgeRepository;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class PersistedSignalServiceTest {

    @Test
    void buildKeywordSignalsDerivesKeywordMetricsFromStoredTouchpointsAndBridges() {
        AcquisitionTouchpointRepository touchpointRepository = Mockito.mock(AcquisitionTouchpointRepository.class);
        AttributionBridgeRepository attributionBridgeRepository = Mockito.mock(AttributionBridgeRepository.class);
        SignalService signalService = new SignalService(touchpointRepository, attributionBridgeRepository);

        Mockito.when(touchpointRepository.findAll()).thenReturn(List.of(
                touchpoint("google", " Loan App ", "app-1"),
                touchpoint("google", "loan app", "app-2")
        ));
        Mockito.when(attributionBridgeRepository.findAll()).thenReturn(List.of(
                bridge("app-1", "loan-1"),
                bridge("app-2", "loan-2")
        ));

        List<SignalService.KeywordSignalResult> results = signalService.buildKeywordSignals();

        assertThat(results).hasSize(3);
        SignalService.KeywordSignalResult result = results.stream()
                .filter(item -> "keyword_trend_signal".equals(item.signalType()))
                .findFirst()
                .orElseThrow();
        assertThat(result.channel()).isEqualTo("google");
        assertThat(result.keywordKey()).isEqualTo("loan app");
        assertThat(result.touchpoints()).isEqualTo(2);
        assertThat(result.attributedFundingCount()).isEqualTo(2);
        assertThat(result.spend()).isEqualByComparingTo("24.00");
        assertThat(result.impressions()).isEqualTo(220L);
        assertThat(result.clicks()).isEqualTo(17L);
        assertThat(result.payload()).containsEntry("signal_type", "keyword_trend_signal");
        assertThat(result.payload()).containsEntry("history", List.of(2));
        assertThat(result.payload()).containsEntry("trend_direction", "flat");
        assertThat(result.payload()).containsEntry("attributed_funding_count", 2);
        assertThat(result.payload()).containsEntry("platform_impressions", 220L);
        assertThat(result.payload()).containsEntry("platform_clicks", 17L);
    }

    @Test
    void buildKeywordSignalsUsesStoredTouchTimeSeriesInsteadOfSyntheticHistory() {
        AcquisitionTouchpointRepository touchpointRepository = Mockito.mock(AcquisitionTouchpointRepository.class);
        AttributionBridgeRepository attributionBridgeRepository = Mockito.mock(AttributionBridgeRepository.class);
        SignalService signalService = new SignalService(touchpointRepository, attributionBridgeRepository);

        Mockito.when(touchpointRepository.findAll()).thenReturn(List.of(
                touchpoint("google", "Loan App", "app-1", "2026-04-16T08:00:00Z"),
                touchpoint("google", "loan app", "app-2", "2026-04-18T08:00:00Z"),
                touchpoint("google", "loan app", "app-3", "2026-04-18T09:00:00Z"),
                touchpoint("google", "loan app", "app-4", "2026-04-18T10:00:00Z")
        ));
        Mockito.when(attributionBridgeRepository.findAll()).thenReturn(List.of());

        List<SignalService.KeywordSignalResult> results = signalService.buildKeywordSignals();

        assertThat(results).hasSize(3);
        SignalService.KeywordSignalResult trendSignal = results.stream()
                .filter(item -> "keyword_trend_signal".equals(item.signalType()))
                .findFirst()
                .orElseThrow();
        assertThat(trendSignal.payload()).containsEntry("history", List.of(1, 3));
        assertThat(trendSignal.payload()).containsEntry("trend_direction", "rising");
    }

    @Test
    void buildKeywordSignalsPersistsTrendAuctionAndCompetitorFamiliesForEachKeyword() {
        AcquisitionTouchpointRepository touchpointRepository = Mockito.mock(AcquisitionTouchpointRepository.class);
        AttributionBridgeRepository attributionBridgeRepository = Mockito.mock(AttributionBridgeRepository.class);
        SignalService signalService = new SignalService(touchpointRepository, attributionBridgeRepository);

        Mockito.when(touchpointRepository.findAll()).thenReturn(List.of(
                touchpoint("google", "MoneyLion alternative", "app-1", "2026-04-16T08:00:00Z"),
                touchpoint("google", "moneylion alternative", "app-2", "2026-04-18T08:00:00Z"),
                touchpoint("google", "moneylion alternative", "app-3", "2026-04-18T09:00:00Z")
        ));
        Mockito.when(attributionBridgeRepository.findAll()).thenReturn(List.of(
                bridge("app-1", "loan-1"),
                bridge("app-2", "loan-2")
        ));

        List<SignalService.KeywordSignalResult> results = signalService.buildKeywordSignals();

        assertThat(results).hasSize(3);
        assertThat(results).extracting(SignalService.KeywordSignalResult::signalType)
                .containsExactlyInAnyOrder("keyword_trend_signal", "auction_signal", "competitor_signal");
        assertThat(results).filteredOn(result -> "auction_signal".equals(result.signalType()))
                .singleElement()
                .satisfies(result -> assertThat(result.payload())
                        .containsEntry("signal_type", "auction_signal")
                        .containsEntry("signal_key", "moneylion alternative")
                        .containsEntry("auction_pressure", "medium")
                        .containsEntry("average_cpc", new BigDecimal("1.29")));
        assertThat(results).filteredOn(result -> "competitor_signal".equals(result.signalType()))
                .singleElement()
                .satisfies(result -> assertThat(result.payload())
                        .containsEntry("signal_type", "competitor_signal")
                        .containsEntry("signal_key", "moneylion alternative")
                        .containsEntry("competitor_terms_detected", List.of("moneylion"))
                        .containsEntry("competitor_keyword", true));
    }

    private static AcquisitionTouchpoint touchpoint(String channel, String keyword, String applicationId) {
        return touchpoint(channel, keyword, applicationId, "2026-04-18T08:00:00Z");
    }

    private static AcquisitionTouchpoint touchpoint(
            String channel,
            String keyword,
            String applicationId,
            String touchTime
    ) {
        AcquisitionTouchpoint touchpoint = new AcquisitionTouchpoint();
        touchpoint.setChannel(channel);
        touchpoint.setKeywordTextSnapshot(keyword);
        touchpoint.setApplicationId(applicationId);
        touchpoint.setTouchTime(OffsetDateTime.parse(touchTime));
        if ("app-1".equals(applicationId)) {
            touchpoint.setPlatformSpend(new BigDecimal("10.50"));
            touchpoint.setPlatformImpressions(100L);
            touchpoint.setPlatformClicks(5L);
        } else {
            touchpoint.setPlatformSpend(new BigDecimal("13.50"));
            touchpoint.setPlatformImpressions(120L);
            touchpoint.setPlatformClicks(12L);
        }
        return touchpoint;
    }

    private static AttributionBridge bridge(String applicationId, String loanId) {
        AttributionBridge bridge = new AttributionBridge();
        bridge.setApplicationId(applicationId);
        bridge.setLoanId(loanId);
        bridge.setResolvedAt(OffsetDateTime.parse("2026-04-18T10:00:00Z"));
        return bridge;
    }
}
