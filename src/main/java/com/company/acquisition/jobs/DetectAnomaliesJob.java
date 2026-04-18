package com.company.acquisition.jobs;

import com.company.acquisition.service.AnomalyDetectionService;
import com.company.acquisition.service.JobRunService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class DetectAnomaliesJob {

    private final AnomalyDetectionService anomalyDetectionService;
    private final JobRunService jobRunService;

    @Autowired
    public DetectAnomaliesJob(AnomalyDetectionService anomalyDetectionService, JobRunService jobRunService) {
        this.anomalyDetectionService = anomalyDetectionService;
        this.jobRunService = jobRunService;
    }

    DetectAnomaliesJob(AnomalyDetectionService anomalyDetectionService) {
        this(anomalyDetectionService, null);
    }

    @Scheduled(cron = "${acquisition.alerts.cron:0 15 * * * *}")
    public void detectHourly() {
        long count = anomalyDetectionService.detectAndPersistAlerts().size();
        if (jobRunService != null) {
            jobRunService.recordSuccess("detect-anomalies", count, java.util.Map.of());
        }
    }
}
