package com.company.acquisition.jobs;

import com.company.acquisition.service.FunnelEventIngestionService;
import com.company.acquisition.service.JobRunService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class IngestFunnelEventsJob {

    private final FunnelEventIngestionService funnelEventIngestionService;
    private final JobRunService jobRunService;

    public IngestFunnelEventsJob(FunnelEventIngestionService funnelEventIngestionService, JobRunService jobRunService) {
        this.funnelEventIngestionService = funnelEventIngestionService;
        this.jobRunService = jobRunService;
    }

    IngestFunnelEventsJob(FunnelEventIngestionService funnelEventIngestionService) {
        this(funnelEventIngestionService, null);
    }

    @Scheduled(cron = "${acquisition.funnel.cron:0 5 * * * *}")
    public void ingest() {
        funnelEventIngestionService.ingestDefaultSnapshot();
        if (jobRunService != null) {
            jobRunService.recordSuccess("ingest-funnel-events", 4, java.util.Map.of());
        }
    }
}
