package com.company.acquisition.jobs;

import static org.mockito.Mockito.verify;

import com.company.acquisition.service.AttributionService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class BuildAttributionBridgesJobTest {

    @Test
    void buildDelegatesToAttributionPersistenceWorkflow() {
        AttributionService attributionService = Mockito.mock(AttributionService.class);
        BuildAttributionBridgesJob job = new BuildAttributionBridgesJob(attributionService);

        job.build();

        verify(attributionService).buildAndPersistBridges();
    }
}
