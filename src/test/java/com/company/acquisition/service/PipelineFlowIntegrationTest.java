package com.company.acquisition.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

import com.company.acquisition.connectors.FunnelEventsClient;
import com.company.acquisition.domain.acquisition.AcquisitionTouchpoint;
import com.company.acquisition.domain.acquisition.AttributionBridge;
import com.company.acquisition.domain.alerts.AnomalyAlert;
import com.company.acquisition.domain.funnel.FunnelEvent;
import com.company.acquisition.domain.recommendations.Recommendation;
import com.company.acquisition.domain.signals.KeywordMaster;
import com.company.acquisition.domain.signals.MarketSignal;
import com.company.acquisition.jobs.BuildSignalsJob;
import com.company.acquisition.jobs.GenerateRecommendationsJob;
import com.company.acquisition.repository.AcquisitionTouchpointRepository;
import com.company.acquisition.repository.AnomalyAlertRepository;
import com.company.acquisition.repository.AttributionBridgeRepository;
import com.company.acquisition.repository.FunnelEventRepository;
import com.company.acquisition.repository.KeywordMasterRepository;
import com.company.acquisition.repository.MarketSignalRepository;
import com.company.acquisition.repository.RecommendationRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class PipelineFlowIntegrationTest {

    @Test
    void pipelineBuildsRecommendationsAndAlertsFromSeededInputs() {
        List<AcquisitionTouchpoint> touchpoints = new ArrayList<>();
        List<KeywordMaster> keywords = new ArrayList<>();
        List<FunnelEvent> funnelEvents = new ArrayList<>();
        List<AttributionBridge> bridges = new ArrayList<>();
        List<MarketSignal> marketSignals = new ArrayList<>();
        List<Recommendation> recommendations = new ArrayList<>();
        List<AnomalyAlert> alerts = new ArrayList<>();

        AcquisitionTouchpointRepository touchpointRepository = Mockito.mock(AcquisitionTouchpointRepository.class);
        KeywordMasterRepository keywordMasterRepository = Mockito.mock(KeywordMasterRepository.class);
        FunnelEventRepository funnelEventRepository = Mockito.mock(FunnelEventRepository.class);
        FunnelEventsClient funnelEventsClient = Mockito.mock(FunnelEventsClient.class);
        AttributionBridgeRepository attributionBridgeRepository = Mockito.mock(AttributionBridgeRepository.class);
        MarketSignalRepository marketSignalRepository = Mockito.mock(MarketSignalRepository.class);
        RecommendationRepository recommendationRepository = Mockito.mock(RecommendationRepository.class);
        AnomalyAlertRepository anomalyAlertRepository = Mockito.mock(AnomalyAlertRepository.class);

        when(touchpointRepository.count()).thenAnswer(inv -> (long) touchpoints.size());
        when(keywordMasterRepository.count()).thenAnswer(inv -> (long) keywords.size());
        when(recommendationRepository.count()).thenAnswer(inv -> (long) recommendations.size());
        when(touchpointRepository.findAll()).thenAnswer(inv -> List.copyOf(touchpoints));
        when(keywordMasterRepository.findByKeywordId(Mockito.anyString())).thenAnswer(inv ->
                keywords.stream().filter(keyword -> keyword.getKeywordId().equals(inv.getArgument(0))).findFirst());
        when(funnelEventRepository.findAll()).thenAnswer(inv -> List.copyOf(funnelEvents));
        when(attributionBridgeRepository.findAll()).thenAnswer(inv -> List.copyOf(bridges));
        when(marketSignalRepository.findAll()).thenAnswer(inv -> List.copyOf(marketSignals));

        when(keywordMasterRepository.saveAll(anyList())).thenAnswer(inv -> {
            keywords.addAll(inv.getArgument(0));
            return inv.getArgument(0);
        });
        when(touchpointRepository.saveAll(anyList())).thenAnswer(inv -> {
            @SuppressWarnings("unchecked")
            List<AcquisitionTouchpoint> saved = inv.getArgument(0);
            long nextId = touchpoints.size() + 1L;
            for (AcquisitionTouchpoint item : saved) {
                item.setId(nextId++);
            }
            touchpoints.addAll(saved);
            return saved;
        });
        when(funnelEventRepository.saveAll(anyList())).thenAnswer(inv -> {
            @SuppressWarnings("unchecked")
            List<FunnelEvent> saved = inv.getArgument(0);
            long nextId = funnelEvents.size() + 1L;
            for (FunnelEvent item : saved) {
                item.setId(nextId++);
            }
            funnelEvents.addAll(saved);
            return saved;
        });
        when(attributionBridgeRepository.saveAll(anyList())).thenAnswer(inv -> {
            bridges.addAll(inv.getArgument(0));
            return inv.getArgument(0);
        });
        when(marketSignalRepository.saveAll(anyList())).thenAnswer(inv -> {
            marketSignals.addAll(inv.getArgument(0));
            return inv.getArgument(0);
        });
        when(recommendationRepository.saveAll(anyList())).thenAnswer(inv -> {
            recommendations.addAll(inv.getArgument(0));
            return inv.getArgument(0);
        });
        when(anomalyAlertRepository.saveAll(anyList())).thenAnswer(inv -> {
            alerts.addAll(inv.getArgument(0));
            return inv.getArgument(0);
        });

        SampleDataSeeder seeder = new SampleDataSeeder(touchpointRepository, keywordMasterRepository);
        FunnelEventIngestionService funnelEventIngestionService = new FunnelEventIngestionService(
                funnelEventRepository,
                funnelEventsClient,
                new ObjectMapper()
        );
        AttributionService attributionService = new AttributionService(
                touchpointRepository,
                funnelEventRepository,
                attributionBridgeRepository,
                new ObjectMapper()
        );
        SignalService signalService = new SignalService(touchpointRepository, attributionBridgeRepository);
        BuildSignalsJob buildSignalsJob = new BuildSignalsJob(marketSignalRepository, signalService);
        RecommendationService recommendationService = new RecommendationService(
                marketSignalRepository,
                keywordMasterRepository,
                new ObjectMapper()
        );
        GenerateRecommendationsJob generateRecommendationsJob = new GenerateRecommendationsJob(
                recommendationRepository,
                recommendationService
        );
        AnomalyDetectionService anomalyDetectionService = new AnomalyDetectionService(
                marketSignalRepository,
                anomalyAlertRepository,
                keywordMasterRepository,
                new ObjectMapper(),
                0.5,
                1
        );

        seeder.seedIfEmpty();
        funnelEventIngestionService.ingestDefaultSnapshot();
        attributionService.buildAndPersistBridges();
        buildSignalsJob.buildSignals();
        generateRecommendationsJob.generateDaily();
        anomalyDetectionService.detectAndPersistAlerts();

        assertThat(keywords).isNotEmpty();
        assertThat(touchpoints).isNotEmpty();
        assertThat(funnelEvents).isNotEmpty();
        assertThat(bridges).isNotEmpty();
        assertThat(marketSignals).isNotEmpty();
        assertThat(recommendations).isNotEmpty();
        assertThat(alerts).isNotEmpty();
    }
}
