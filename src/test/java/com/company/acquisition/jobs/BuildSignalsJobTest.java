package com.company.acquisition.jobs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.company.acquisition.domain.signals.MarketSignal;
import com.company.acquisition.repository.MarketSignalRepository;
import com.company.acquisition.service.SignalService;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

class BuildSignalsJobTest {

    @Test
    void buildSignalsPersistsLatestSignalsToRepository() {
        MarketSignalRepository marketSignalRepository = Mockito.mock(MarketSignalRepository.class);
        when(marketSignalRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        SignalService signalService = Mockito.mock(SignalService.class);
        when(signalService.buildKeywordSignals()).thenReturn(List.of(
                new SignalService.KeywordSignalResult(
                        "google",
                        "loan app",
                        Map.of("signal_type", "keyword_trend_signal", "trend_direction", "rising"),
                        2,
                        1
                )
        ));

        BuildSignalsJob job = new BuildSignalsJob(marketSignalRepository, signalService);

        job.buildSignals();

        ArgumentCaptor<List<MarketSignal>> saved = ArgumentCaptor.forClass(List.class);
        verify(marketSignalRepository).saveAll(saved.capture());

        assertThat(saved.getValue()).hasSize(1);
        assertThat(saved.getValue()).extracting(MarketSignal::getChannel)
                .containsExactly("google");
        assertThat(saved.getValue()).allSatisfy(signal -> assertThat(signal.getMetricsJson()).isNotBlank());
    }
}
