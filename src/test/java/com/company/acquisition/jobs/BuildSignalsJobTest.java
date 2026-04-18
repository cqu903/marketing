package com.company.acquisition.jobs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.company.acquisition.domain.signals.MarketSignal;
import com.company.acquisition.repository.MarketSignalRepository;
import com.company.acquisition.service.KeywordMasterService;
import com.company.acquisition.service.SignalService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class BuildSignalsJobTest {

    @Test
    void buildSignalsRefreshesKeywordMasterBeforePersistingSignals() {
        MarketSignalRepository marketSignalRepository = Mockito.mock(MarketSignalRepository.class);
        SignalService signalService = Mockito.mock(SignalService.class);
        KeywordMasterService keywordMasterService = Mockito.mock(KeywordMasterService.class);
        when(signalService.buildKeywordSignals()).thenReturn(List.of());
        BuildSignalsJob job = new BuildSignalsJob(
                marketSignalRepository,
                signalService,
                keywordMasterService
        );

        job.buildSignals();

        verify(keywordMasterService).refreshFromTouchpoints();
        verify(signalService).buildKeywordSignals();
    }

    @Test
    void buildSignalsPersistsSignalTypeForEverySignalFamily() {
        MarketSignalRepository marketSignalRepository = Mockito.mock(MarketSignalRepository.class);
        SignalService signalService = Mockito.mock(SignalService.class);
        when(signalService.buildKeywordSignals()).thenReturn(List.of(
                new SignalService.KeywordSignalResult(
                        "google",
                        "loan app",
                        "keyword_trend_signal",
                        java.util.Map.<String, Object>of("signal_type", "keyword_trend_signal"),
                        java.math.BigDecimal.ONE,
                        100L,
                        10L,
                        2L,
                        1L
                ),
                new SignalService.KeywordSignalResult(
                        "google",
                        "loan app",
                        "auction_signal",
                        java.util.Map.<String, Object>of("signal_type", "auction_signal"),
                        java.math.BigDecimal.ONE,
                        100L,
                        10L,
                        2L,
                        1L
                ),
                new SignalService.KeywordSignalResult(
                        "google",
                        "loan app",
                        "funnel_quality_signal",
                        java.util.Map.<String, Object>of("signal_type", "funnel_quality_signal"),
                        java.math.BigDecimal.ONE,
                        100L,
                        10L,
                        2L,
                        1L
                )
        ));
        when(marketSignalRepository.saveAll(org.mockito.ArgumentMatchers.anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));
        BuildSignalsJob job = new BuildSignalsJob(marketSignalRepository, signalService);

        job.buildSignals();

        @SuppressWarnings("unchecked")
        var captor = org.mockito.ArgumentCaptor.forClass(List.class);
        verify(marketSignalRepository).saveAll(captor.capture());
        assertThat((List<MarketSignal>) captor.getValue())
                .extracting(MarketSignal::getSignalType)
                .containsExactly("keyword_trend_signal", "auction_signal", "funnel_quality_signal");
    }
}
