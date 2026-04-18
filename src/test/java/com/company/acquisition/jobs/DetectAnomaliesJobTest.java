package com.company.acquisition.jobs;

import static org.mockito.Mockito.verify;

import com.company.acquisition.service.AnomalyDetectionService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class DetectAnomaliesJobTest {

    @Test
    void detectHourlyDelegatesToAnomalyDetectionService() {
        AnomalyDetectionService anomalyDetectionService = Mockito.mock(AnomalyDetectionService.class);
        DetectAnomaliesJob job = new DetectAnomaliesJob(anomalyDetectionService);

        job.detectHourly();

        verify(anomalyDetectionService).detectAndPersistAlerts();
    }
}
