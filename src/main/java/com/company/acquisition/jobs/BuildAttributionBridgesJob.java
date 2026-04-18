package com.company.acquisition.jobs;

import com.company.acquisition.service.AttributionService;
import com.company.acquisition.service.JobRunService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class BuildAttributionBridgesJob {

    private final AttributionService attributionService;
    private final JobRunService jobRunService;

    @Autowired
    public BuildAttributionBridgesJob(AttributionService attributionService, JobRunService jobRunService) {
        this.attributionService = attributionService;
        this.jobRunService = jobRunService;
    }

    BuildAttributionBridgesJob(AttributionService attributionService) {
        this(attributionService, null);
    }

    @Scheduled(cron = "${acquisition.attribution.cron:0 10 * * * *}")
    public void build() {
        attributionService.buildAndPersistBridges();
        if (jobRunService != null) {
            jobRunService.recordSuccess("build-attribution-bridges", 1, java.util.Map.of());
        }
    }
}
