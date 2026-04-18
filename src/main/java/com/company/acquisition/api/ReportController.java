package com.company.acquisition.api;

import com.company.acquisition.repository.AnomalyAlertRepository;
import com.company.acquisition.repository.JobRunRepository;
import com.company.acquisition.repository.RecommendationRepository;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ReportController {

    private final RecommendationRepository recommendationRepository;
    private final AnomalyAlertRepository anomalyAlertRepository;
    private final JobRunRepository jobRunRepository;

    public ReportController(
            RecommendationRepository recommendationRepository,
            AnomalyAlertRepository anomalyAlertRepository,
            JobRunRepository jobRunRepository
    ) {
        this.recommendationRepository = recommendationRepository;
        this.anomalyAlertRepository = anomalyAlertRepository;
        this.jobRunRepository = jobRunRepository;
    }

    @GetMapping("/reports/summary")
    public Map<String, Object> summary() {
        long recommendationCount = recommendationRepository.count();
        long anomalyCount = anomalyAlertRepository.count();
        long openAnomalyCount = anomalyAlertRepository.findAllByStatusOrderByDetectedAtDesc("open").size();

        return Map.of(
                "recommendations", recommendationCount,
                "anomalies", anomalyCount,
                "openAnomalies", openAnomalyCount,
                "recentJobRuns", jobRunRepository.findTop10ByOrderByFinishedAtDesc().size()
        );
    }
}
