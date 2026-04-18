package com.company.acquisition.jobs;

import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.company.acquisition.service.FunnelEventIngestionService;
import com.company.acquisition.service.JobRunService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class IngestFunnelEventsJobTest {

    @Test
    void ingestDelegatesToWindowedFunnelIngestionAndRecordsWindowMetadata() {
        FunnelEventIngestionService funnelEventIngestionService = Mockito.mock(FunnelEventIngestionService.class);
        JobRunService jobRunService = Mockito.mock(JobRunService.class);
        Clock clock = Clock.fixed(Instant.parse("2026-04-18T12:00:00Z"), ZoneOffset.UTC);
        IngestFunnelEventsJob job = new IngestFunnelEventsJob(
                funnelEventIngestionService,
                jobRunService,
                Duration.ofHours(2),
                clock
        );
        Mockito.when(funnelEventIngestionService.ingestLatestWindow(
                Mockito.any(),
                Mockito.any()
        )).thenReturn(new FunnelEventIngestionService.IngestionReport(
                3,
                List.of("row 2: funding_disbursed requires loan_id")
        ));

        job.ingest();

        verify(funnelEventIngestionService).ingestLatestWindow(
                java.time.OffsetDateTime.parse("2026-04-18T10:00:00Z"),
                java.time.OffsetDateTime.parse("2026-04-18T12:00:00Z")
        );
        verify(jobRunService).recordSuccess(
                Mockito.eq("ingest-funnel-events"),
                Mockito.eq(3L),
                Mockito.argThat(details ->
                        "2026-04-18T10:00Z".equals(String.valueOf(details.get("windowStart")))
                                && "2026-04-18T12:00Z".equals(String.valueOf(details.get("windowEnd")))
                                && ((List<?>) details.get("validationErrors")).size() == 1
                )
        );
    }

    @Test
    void ingestRecordsFailureWhenWindowedIngestionRaisesUnhandledException() {
        FunnelEventIngestionService funnelEventIngestionService = Mockito.mock(FunnelEventIngestionService.class);
        JobRunService jobRunService = Mockito.mock(JobRunService.class);
        IngestFunnelEventsJob job = new IngestFunnelEventsJob(
                funnelEventIngestionService,
                jobRunService,
                Duration.ofHours(1),
                Clock.fixed(Instant.parse("2026-04-18T12:00:00Z"), ZoneOffset.UTC)
        );
        Mockito.when(funnelEventIngestionService.ingestLatestWindow(Mockito.any(), Mockito.any()))
                .thenThrow(new IllegalStateException("funnel connector offline"));

        job.ingest();

        verify(jobRunService).recordFailure(
                Mockito.eq("ingest-funnel-events"),
                Mockito.argThat(details -> "funnel connector offline".equals(details.get("error")))
        );
        verify(jobRunService, never()).recordSuccess(Mockito.eq("ingest-funnel-events"), Mockito.anyLong(), anyMap());
    }
}
