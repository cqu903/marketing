package com.company.acquisition.jobs;

import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.company.acquisition.service.IngestionService;
import com.company.acquisition.service.JobRunService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class IngestChannelsJobTest {

    @Test
    void ingestRecordsSuccessWithValidationDetails() {
        IngestionService ingestionService = Mockito.mock(IngestionService.class);
        JobRunService jobRunService = Mockito.mock(JobRunService.class);
        when(ingestionService.ingestAllChannels()).thenReturn(new IngestionService.IngestionReport(
                2,
                List.of("meta"),
                List.of(new IngestionService.IngestionValidationError("google", 1, "Missing required field 'touch_time'"))
        ));
        IngestChannelsJob job = new IngestChannelsJob(ingestionService, jobRunService);

        job.ingest();

        verify(jobRunService).recordSuccess(
                Mockito.eq("ingest-channels"),
                Mockito.eq(2L),
                Mockito.argThat(details ->
                        details.containsKey("emptyChannels")
                                && details.containsKey("validationErrors")
                )
        );
    }

    @Test
    void ingestRecordsFailureWhenConnectorRaisesUnhandledException() {
        IngestionService ingestionService = Mockito.mock(IngestionService.class);
        JobRunService jobRunService = Mockito.mock(JobRunService.class);
        when(ingestionService.ingestAllChannels()).thenThrow(new IllegalStateException("connector offline"));
        IngestChannelsJob job = new IngestChannelsJob(ingestionService, jobRunService);

        job.ingest();

        verify(jobRunService).recordFailure(
                Mockito.eq("ingest-channels"),
                Mockito.argThat(details -> "connector offline".equals(details.get("error")))
        );
        verify(jobRunService, never()).recordSuccess(Mockito.eq("ingest-channels"), Mockito.anyLong(), anyMap());
    }
}
