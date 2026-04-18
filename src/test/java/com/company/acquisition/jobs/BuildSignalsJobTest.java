package com.company.acquisition.jobs;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
}
