package com.company.acquisition;

import com.company.acquisition.config.AcquisitionProperties;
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
import org.springframework.boot.SpringApplication;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

import javax.sql.DataSource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

@SpringBootApplication
@EnableConfigurationProperties(AcquisitionProperties.class)
@EnableScheduling
public class AcquisitionDecisionApplication {

    public static void main(String[] args) {
        SpringApplication.run(AcquisitionDecisionApplication.class, args);
    }

    @Bean
    public DataSource dataSource(AcquisitionProperties properties) {
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setDriverClassName("com.mysql.cj.jdbc.Driver");
        dataSource.setUrl(properties.getDatabaseUrl());
        dataSource.setUsername(properties.getDatabaseUsername());
        dataSource.setPassword(properties.getDatabasePassword());
        return dataSource;
    }

    @Bean
    public ApplicationRunner recommendationBootstrap(
            ObjectProvider<SampleDataSeeder> sampleDataSeederProvider,
            ObjectProvider<IngestChannelsJob> channelJobProvider,
            ObjectProvider<IngestFunnelEventsJob> funnelJobProvider,
            ObjectProvider<BuildAttributionBridgesJob> attributionJobProvider,
            ObjectProvider<BuildSignalsJob> signalJobProvider,
            ObjectProvider<GenerateRecommendationsJob> jobProvider,
            ObjectProvider<DetectAnomaliesJob> anomalyJobProvider,
            ObjectProvider<RecommendationRepository> repositoryProvider,
            ObjectProvider<FunnelEventRepository> funnelEventRepositoryProvider,
            ObjectProvider<AttributionBridgeRepository> attributionBridgeRepositoryProvider,
            ObjectProvider<MarketSignalRepository> marketSignalRepositoryProvider,
            ObjectProvider<AnomalyAlertRepository> anomalyAlertRepositoryProvider
    ) {
        return args -> {
            SampleDataSeeder sampleDataSeeder = sampleDataSeederProvider.getIfAvailable();
            if (sampleDataSeeder != null) {
                sampleDataSeeder.seedKeywordsIfEmpty();
            }
            IngestChannelsJob ingestChannelsJob = channelJobProvider.getIfAvailable();
            if (ingestChannelsJob != null) {
                ingestChannelsJob.ingest();
            }
            if (sampleDataSeeder != null) {
                sampleDataSeeder.seedTouchpointsIfEmpty();
            }
            IngestFunnelEventsJob ingestFunnelEventsJob = funnelJobProvider.getIfAvailable();
            FunnelEventRepository funnelEventRepository = funnelEventRepositoryProvider.getIfAvailable();
            if (ingestFunnelEventsJob != null
                    && funnelEventRepository != null
                    && funnelEventRepository.count() == 0) {
                ingestFunnelEventsJob.ingest();
            }
            BuildAttributionBridgesJob buildAttributionBridgesJob = attributionJobProvider.getIfAvailable();
            AttributionBridgeRepository attributionBridgeRepository = attributionBridgeRepositoryProvider.getIfAvailable();
            if (buildAttributionBridgesJob != null
                    && attributionBridgeRepository != null
                    && attributionBridgeRepository.count() == 0) {
                buildAttributionBridgesJob.build();
            }
            BuildSignalsJob buildSignalsJob = signalJobProvider.getIfAvailable();
            MarketSignalRepository marketSignalRepository = marketSignalRepositoryProvider.getIfAvailable();
            if (buildSignalsJob != null
                    && marketSignalRepository != null
                    && marketSignalRepository.count() == 0) {
                buildSignalsJob.buildSignals();
            }
            GenerateRecommendationsJob generateRecommendationsJob = jobProvider.getIfAvailable();
            RecommendationRepository recommendationRepository = repositoryProvider.getIfAvailable();
            if (generateRecommendationsJob == null) {
                return;
            }
            if (recommendationRepository == null || recommendationRepository.count() == 0) {
                generateRecommendationsJob.generateDaily();
            }
            DetectAnomaliesJob detectAnomaliesJob = anomalyJobProvider.getIfAvailable();
            AnomalyAlertRepository anomalyAlertRepository = anomalyAlertRepositoryProvider.getIfAvailable();
            if (detectAnomaliesJob != null
                    && anomalyAlertRepository != null
                    && anomalyAlertRepository.count() == 0) {
                detectAnomaliesJob.detectHourly();
            }
        };
    }
}
