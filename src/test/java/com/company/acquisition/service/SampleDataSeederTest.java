package com.company.acquisition.service;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.company.acquisition.repository.AcquisitionTouchpointRepository;
import com.company.acquisition.repository.KeywordMasterRepository;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class SampleDataSeederTest {

    @Test
    void seedIfEmptyPersistsKeywordsAndTouchpointsOnce() {
        AcquisitionTouchpointRepository touchpointRepository = Mockito.mock(AcquisitionTouchpointRepository.class);
        KeywordMasterRepository keywordMasterRepository = Mockito.mock(KeywordMasterRepository.class);
        when(touchpointRepository.count()).thenReturn(0L);
        when(keywordMasterRepository.count()).thenReturn(0L);
        SampleDataSeeder seeder = new SampleDataSeeder(touchpointRepository, keywordMasterRepository);

        seeder.seedIfEmpty();

        verify(keywordMasterRepository).saveAll(anyList());
        verify(touchpointRepository).saveAll(anyList());
    }
}
