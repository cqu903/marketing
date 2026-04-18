package com.company.acquisition;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.company.acquisition.jobs.BuildAttributionBridgesJob;
import com.company.acquisition.jobs.BuildSignalsJob;
import com.company.acquisition.jobs.DetectAnomaliesJob;
import com.company.acquisition.jobs.GenerateRecommendationsJob;
import com.company.acquisition.jobs.IngestChannelsJob;
import com.company.acquisition.jobs.IngestFunnelEventsJob;
import com.company.acquisition.repository.AnomalyAlertRepository;
import com.company.acquisition.repository.AttributionBridgeRepository;
import com.company.acquisition.repository.FunnelEventRepository;
import com.company.acquisition.repository.MarketSignalRepository;
import com.company.acquisition.repository.RecommendationRepository;
import com.company.acquisition.service.SampleDataSeeder;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.ApplicationRunner;

class AcquisitionDecisionApplicationTest {

    @Test
    void bootstrapSkipsPipelineJobsWhenDerivedStoresAlreadyHaveData() throws Exception {
        AcquisitionDecisionApplication application = new AcquisitionDecisionApplication();
        SampleDataSeeder seeder = Mockito.mock(SampleDataSeeder.class);
        IngestChannelsJob channelJob = Mockito.mock(IngestChannelsJob.class);
        IngestFunnelEventsJob funnelJob = Mockito.mock(IngestFunnelEventsJob.class);
        BuildAttributionBridgesJob attributionJob = Mockito.mock(BuildAttributionBridgesJob.class);
        BuildSignalsJob signalsJob = Mockito.mock(BuildSignalsJob.class);
        GenerateRecommendationsJob recommendationsJob = Mockito.mock(GenerateRecommendationsJob.class);
        DetectAnomaliesJob anomaliesJob = Mockito.mock(DetectAnomaliesJob.class);
        RecommendationRepository recommendationRepository = Mockito.mock(RecommendationRepository.class);
        FunnelEventRepository funnelEventRepository = Mockito.mock(FunnelEventRepository.class);
        AttributionBridgeRepository attributionBridgeRepository = Mockito.mock(AttributionBridgeRepository.class);
        MarketSignalRepository marketSignalRepository = Mockito.mock(MarketSignalRepository.class);
        AnomalyAlertRepository anomalyAlertRepository = Mockito.mock(AnomalyAlertRepository.class);

        when(funnelEventRepository.count()).thenReturn(4L);
        when(attributionBridgeRepository.count()).thenReturn(5L);
        when(marketSignalRepository.count()).thenReturn(6L);
        when(recommendationRepository.count()).thenReturn(7L);
        when(anomalyAlertRepository.count()).thenReturn(8L);

        ApplicationRunner runner = application.recommendationBootstrap(
                provider(seeder),
                provider(channelJob),
                provider(funnelJob),
                provider(attributionJob),
                provider(signalsJob),
                provider(recommendationsJob),
                provider(anomaliesJob),
                provider(recommendationRepository),
                provider(funnelEventRepository),
                provider(attributionBridgeRepository),
                provider(marketSignalRepository),
                provider(anomalyAlertRepository)
        );

        runner.run(null);

        verify(seeder).seedKeywordsIfEmpty();
        verify(channelJob).ingest();
        verify(seeder).seedTouchpointsIfEmpty();
        verify(funnelJob, never()).ingest();
        verify(attributionJob, never()).build();
        verify(signalsJob, never()).buildSignals();
        verify(recommendationsJob, never()).generateDaily();
        verify(anomaliesJob, never()).detectHourly();
    }

    @Test
    void overloadedScheduledJobsMarkRuntimeConstructorForAutowiredSelection() throws Exception {
        assertAutowiredRuntimeConstructor(IngestChannelsJob.class, com.company.acquisition.service.IngestionService.class,
                com.company.acquisition.service.JobRunService.class);
        assertAutowiredRuntimeConstructor(IngestFunnelEventsJob.class, com.company.acquisition.service.FunnelEventIngestionService.class,
                com.company.acquisition.service.JobRunService.class, java.time.Duration.class);
        assertAutowiredRuntimeConstructor(BuildAttributionBridgesJob.class, com.company.acquisition.service.AttributionService.class,
                com.company.acquisition.service.JobRunService.class);
        assertAutowiredRuntimeConstructor(GenerateRecommendationsJob.class, com.company.acquisition.repository.RecommendationRepository.class,
                com.company.acquisition.service.RecommendationService.class, com.company.acquisition.service.JobRunService.class);
        assertAutowiredRuntimeConstructor(DetectAnomaliesJob.class, com.company.acquisition.service.AnomalyDetectionService.class,
                com.company.acquisition.service.JobRunService.class);
        assertAutowiredRuntimeConstructor(com.company.acquisition.service.SignalService.class,
                com.company.acquisition.repository.AcquisitionTouchpointRepository.class,
                com.company.acquisition.repository.AttributionBridgeRepository.class,
                com.company.acquisition.repository.FunnelEventRepository.class);
        assertAutowiredRuntimeConstructor(com.company.acquisition.service.RecommendationService.class,
                com.company.acquisition.repository.MarketSignalRepository.class,
                com.company.acquisition.repository.KeywordMasterRepository.class,
                com.fasterxml.jackson.databind.ObjectMapper.class,
                double.class,
                double.class,
                double.class,
                boolean.class);
    }

    private static <T> ObjectProvider<T> provider(T value) {
        return new ObjectProvider<>() {
            @Override
            public T getObject(Object... args) {
                return value;
            }

            @Override
            public T getIfAvailable() {
                return value;
            }

            @Override
            public T getIfUnique() {
                return value;
            }

            @Override
            public T getObject() {
                return value;
            }
        };
    }

    private static void assertAutowiredRuntimeConstructor(Class<?> type, Class<?>... parameterTypes) throws Exception {
        var constructor = type.getDeclaredConstructor(parameterTypes);
        org.assertj.core.api.Assertions.assertThat(constructor.isAnnotationPresent(Autowired.class))
                .as("Expected @Autowired on %s runtime constructor", type.getSimpleName())
                .isTrue();
    }
}
