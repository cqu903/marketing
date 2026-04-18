package com.company.acquisition;

import com.company.acquisition.config.AcquisitionProperties;
import com.company.acquisition.jobs.GenerateRecommendationsJob;
import com.company.acquisition.repository.RecommendationRepository;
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
            ObjectProvider<GenerateRecommendationsJob> jobProvider,
            ObjectProvider<RecommendationRepository> repositoryProvider
    ) {
        return args -> {
            GenerateRecommendationsJob generateRecommendationsJob = jobProvider.getIfAvailable();
            RecommendationRepository recommendationRepository = repositoryProvider.getIfAvailable();
            if (generateRecommendationsJob == null) {
                return;
            }
            if (recommendationRepository == null || recommendationRepository.count() == 0) {
                generateRecommendationsJob.generateDaily();
            }
        };
    }
}
