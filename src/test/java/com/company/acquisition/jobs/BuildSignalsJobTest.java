package com.company.acquisition.jobs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.company.acquisition.domain.signals.MarketSignal;
import com.company.acquisition.repository.MarketSignalRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

class BuildSignalsJobTest {

    @Test
    void buildSignalsPersistsLatestSignalsToRepository() {
        MarketSignalRepository marketSignalRepository = Mockito.mock(MarketSignalRepository.class);
        when(marketSignalRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        BuildSignalsJob job = new BuildSignalsJob(marketSignalRepository, new ObjectMapper());

        job.buildSignals();

        ArgumentCaptor<List<MarketSignal>> saved = ArgumentCaptor.forClass(List.class);
        verify(marketSignalRepository).saveAll(saved.capture());

        assertThat(saved.getValue()).hasSize(2);
        assertThat(saved.getValue()).extracting(MarketSignal::getChannel)
                .containsExactlyInAnyOrder("keyword_trend_signal", "competitor_signal");
        assertThat(saved.getValue()).allSatisfy(signal -> assertThat(signal.getMetricsJson()).isNotBlank());
    }
}
