package com.company.acquisition.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.company.acquisition.domain.signals.KeywordMaster;
import com.company.acquisition.repository.AcquisitionTouchpointRepository;
import com.company.acquisition.repository.KeywordMasterRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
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

    @Test
    void seedIfEmptyAssignsExpandedKeywordMasterFields() {
        AcquisitionTouchpointRepository touchpointRepository = Mockito.mock(AcquisitionTouchpointRepository.class);
        KeywordMasterRepository keywordMasterRepository = Mockito.mock(KeywordMasterRepository.class);
        when(touchpointRepository.count()).thenReturn(1L);
        when(keywordMasterRepository.count()).thenReturn(0L);
        SampleDataSeeder seeder = new SampleDataSeeder(touchpointRepository, keywordMasterRepository);

        seeder.seedIfEmpty();

        ArgumentCaptor<List<KeywordMaster>> captor = ArgumentCaptor.forClass(List.class);
        verify(keywordMasterRepository).saveAll(captor.capture());
        assertThat(captor.getValue())
                .extracting(
                        KeywordMaster::getNormalizedKeyword,
                        KeywordMaster::getRawKeywordText,
                        KeywordMaster::getIntentType,
                        KeywordMaster::getTheme,
                        KeywordMaster::getKeywordCluster,
                        KeywordMaster::getChannelApplicability,
                        KeywordMaster::getStatus
                )
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple(
                                "loan app",
                                "loan app",
                                "generic",
                                "lending",
                                "web-generic",
                                "web",
                                "priority"
                        ),
                        org.assertj.core.groups.Tuple.tuple(
                                "brand term",
                                "brand term",
                                "brand",
                                "brand",
                                "app-defense",
                                "app",
                                "watchlist"
                        )
                );
    }
}
