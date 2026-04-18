package com.company.acquisition.jobs;

import com.company.acquisition.service.IngestionService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class IngestChannelsJob {

    private final IngestionService ingestionService;

    public IngestChannelsJob(IngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    @Scheduled(cron = "${acquisition.ingestion.cron:0 0/15 * * * *}")
    public void ingest() {
        ingestionService.ingestAllChannels();
    }
}
