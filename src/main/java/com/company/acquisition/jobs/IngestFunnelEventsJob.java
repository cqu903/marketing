package com.company.acquisition.jobs;

import com.company.acquisition.service.FunnelEventIngestionService;
import com.company.acquisition.service.JobRunService;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class IngestFunnelEventsJob {

    private final FunnelEventIngestionService funnelEventIngestionService;
    private final JobRunService jobRunService;
    private final Duration lookback;
    private final Clock clock;

    @Autowired
    public IngestFunnelEventsJob(
            FunnelEventIngestionService funnelEventIngestionService,
            JobRunService jobRunService,
            @Value("${acquisition.funnel.lookback:PT1H}") Duration lookback
    ) {
        this(funnelEventIngestionService, jobRunService, lookback, Clock.systemUTC());
    }

    IngestFunnelEventsJob(
            FunnelEventIngestionService funnelEventIngestionService,
            JobRunService jobRunService,
            Duration lookback,
            Clock clock
    ) {
        this.funnelEventIngestionService = funnelEventIngestionService;
        this.jobRunService = jobRunService;
        this.lookback = lookback;
        this.clock = clock;
    }

    @Scheduled(cron = "${acquisition.funnel.cron:0 5 * * * *}")
    public void ingest() {
        OffsetDateTime windowEnd = OffsetDateTime.now(clock);
        OffsetDateTime windowStart = windowEnd.minus(lookback);
        try {
            FunnelEventIngestionService.IngestionReport report =
                    funnelEventIngestionService.ingestLatestWindow(windowStart, windowEnd);
            if (jobRunService != null) {
                jobRunService.recordSuccess(
                        "ingest-funnel-events",
                        report.persistedCount(),
                        Map.of(
                                "windowStart", windowStart.toString(),
                                "windowEnd", windowEnd.toString(),
                                "validationErrors", report.validationErrors()
                        )
                );
            }
        } catch (RuntimeException exception) {
            if (jobRunService != null) {
                jobRunService.recordFailure("ingest-funnel-events", Map.of("error", exception.getMessage()));
            }
        }
    }
}
