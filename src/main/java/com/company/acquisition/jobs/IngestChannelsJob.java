package com.company.acquisition.jobs;

import com.company.acquisition.service.IngestionService;
import com.company.acquisition.service.JobRunService;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class IngestChannelsJob {

    private final IngestionService ingestionService;
    private final JobRunService jobRunService;

    @Autowired
    public IngestChannelsJob(IngestionService ingestionService, JobRunService jobRunService) {
        this.ingestionService = ingestionService;
        this.jobRunService = jobRunService;
    }

    IngestChannelsJob(IngestionService ingestionService) {
        this(ingestionService, null);
    }

    @Scheduled(cron = "${acquisition.ingestion.cron:0 0/15 * * * *}")
    public void ingest() {
        try {
            IngestionService.IngestionReport report = ingestionService.ingestAllChannels();
            if (jobRunService != null) {
                jobRunService.recordSuccess(
                        "ingest-channels",
                        report.persistedCount(),
                        Map.of(
                                "emptyChannels", report.emptyChannels(),
                                "validationErrors", report.validationErrors()
                        )
                );
            }
        } catch (RuntimeException exception) {
            if (jobRunService != null) {
                jobRunService.recordFailure("ingest-channels", Map.of("error", exception.getMessage()));
                return;
            }
            throw exception;
        }
    }
}
