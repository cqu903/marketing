package com.company.acquisition.jobs;

import static org.mockito.Mockito.verify;

import com.company.acquisition.service.FunnelEventIngestionService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class IngestFunnelEventsJobTest {

    @Test
    void ingestDelegatesToDefaultSnapshotIngestionService() {
        FunnelEventIngestionService funnelEventIngestionService = Mockito.mock(FunnelEventIngestionService.class);
        IngestFunnelEventsJob job = new IngestFunnelEventsJob(funnelEventIngestionService);

        job.ingest();

        verify(funnelEventIngestionService).ingestDefaultSnapshot();
    }
}
