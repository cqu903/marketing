package com.company.acquisition.api;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.company.acquisition.domain.alerts.AnomalyAlert;
import com.company.acquisition.repository.JobRunRepository;
import com.company.acquisition.repository.AnomalyAlertRepository;
import com.company.acquisition.repository.RecommendationRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ReportController.class)
class ReportControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private RecommendationRepository recommendationRepository;

    @MockBean
    private AnomalyAlertRepository anomalyAlertRepository;

    @MockBean
    private JobRunRepository jobRunRepository;

    @Test
    void summaryReturnsRecommendationAndAnomalyCounts() throws Exception {
        when(recommendationRepository.count()).thenReturn(5L);
        when(anomalyAlertRepository.count()).thenReturn(3L);
        when(anomalyAlertRepository.findAllByStatusOrderByDetectedAtDesc("open"))
                .thenReturn(List.of(new AnomalyAlert(), new AnomalyAlert()));
        when(jobRunRepository.findTop10ByOrderByFinishedAtDesc()).thenReturn(List.of(
                new com.company.acquisition.domain.ops.JobRun()
        ));

        mockMvc.perform(get("/reports/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendations").value(5))
                .andExpect(jsonPath("$.anomalies").value(3))
                .andExpect(jsonPath("$.openAnomalies").value(2))
                .andExpect(jsonPath("$.recentJobRuns").value(1));
    }
}
