package com.company.acquisition.api;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.company.acquisition.domain.alerts.AnomalyAlert;
import com.company.acquisition.repository.AnomalyAlertRepository;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AnomalyAlertController.class)
class AnomalyAlertControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AnomalyAlertRepository anomalyAlertRepository;

    @Test
    void listAlertsReturnsPersistedAlerts() throws Exception {
        when(anomalyAlertRepository.findAll()).thenReturn(List.of(sampleAlert()));

        mockMvc.perform(get("/anomalies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].alertType").value("cpa_spike"))
                .andExpect(jsonPath("$.items[0].severity").value("high"))
                .andExpect(jsonPath("$.items[0].details.effective_cpa").value(9000.0));
    }

    @Test
    void listAlertsSupportsStatusFilter() throws Exception {
        when(anomalyAlertRepository.findAllByStatusOrderByDetectedAtDesc("open")).thenReturn(List.of(sampleAlert()));

        mockMvc.perform(get("/anomalies").param("status", "open"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].status").value("open"));
    }

    @Test
    void listAlertsSupportsSeverityAndTypeFilters() throws Exception {
        when(anomalyAlertRepository.findAll()).thenReturn(List.of(sampleAlert()));

        mockMvc.perform(get("/anomalies")
                        .param("severity", "high")
                        .param("alertType", "cpa_spike"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].alertType").value("cpa_spike"));
    }

    private static AnomalyAlert sampleAlert() {
        AnomalyAlert alert = new AnomalyAlert();
        alert.setId(1L);
        alert.setAlertType("cpa_spike");
        alert.setSeverity("high");
        alert.setStatus("open");
        alert.setChannel("google");
        alert.setKeywordId("loan app");
        alert.setSummary("CPA exceeded configured threshold");
        alert.setDetailsJson("{\"effective_cpa\":9000.0}");
        alert.setDetectedAt(OffsetDateTime.parse("2026-04-18T12:00:00Z"));
        return alert;
    }
}
