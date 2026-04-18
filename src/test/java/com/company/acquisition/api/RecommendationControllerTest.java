package com.company.acquisition.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.company.acquisition.domain.recommendations.Recommendation;
import com.company.acquisition.domain.recommendations.RecommendationFeedback;
import com.company.acquisition.repository.RecommendationFeedbackRepository;
import com.company.acquisition.repository.RecommendationRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@WebMvcTest(RecommendationController.class)
class RecommendationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private RecommendationRepository recommendationRepository;

    @MockBean
    private RecommendationFeedbackRepository recommendationFeedbackRepository;

    @Test
    void listRecommendationsReturnsItems() throws Exception {
        when(recommendationRepository.findAll(PageRequest.of(0, 20, org.springframework.data.domain.Sort.by(
                org.springframework.data.domain.Sort.Direction.DESC, "recommendationDate").and(
                org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "id")))))
                .thenReturn(new PageImpl<>(List.of(sampleRecommendation()), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/recommendations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.items[0].recommendationId").value("rec-123"))
                .andExpect(jsonPath("$.items[0].actionType").value("raise_bid"))
                .andExpect(jsonPath("$.items[0].reasonCodes[0]").value("trend_rising"))
                .andExpect(jsonPath("$.items[0].status").value("generated"))
                .andExpect(jsonPath("$.meta.page").value(0))
                .andExpect(jsonPath("$.meta.size").value(20))
                .andExpect(jsonPath("$.meta.totalItems").value(1))
                .andExpect(jsonPath("$.meta.sortBy").value("recommendationDate"))
                .andExpect(jsonPath("$.meta.sortDirection").value("desc"));
    }

    @Test
    void listRecommendationsSupportsPagingFilteringAndSorting() throws Exception {
        when(recommendationRepository.findAllByStatus(
                org.mockito.ArgumentMatchers.eq("generated"),
                org.mockito.ArgumentMatchers.any(org.springframework.data.domain.Pageable.class)
        )).thenReturn(new PageImpl<>(List.of(sampleRecommendation()), PageRequest.of(1, 5), 6));

        mockMvc.perform(get("/recommendations")
                        .param("page", "1")
                        .param("size", "5")
                        .param("sortBy", "confidenceScore")
                        .param("sortDirection", "asc")
                        .param("status", "generated"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].recommendationId").value("rec-123"))
                .andExpect(jsonPath("$.meta.page").value(1))
                .andExpect(jsonPath("$.meta.size").value(5))
                .andExpect(jsonPath("$.meta.totalItems").value(6))
                .andExpect(jsonPath("$.meta.totalPages").value(2))
                .andExpect(jsonPath("$.meta.sortBy").value("confidenceScore"))
                .andExpect(jsonPath("$.meta.sortDirection").value("asc"))
                .andExpect(jsonPath("$.meta.status").value("generated"));
    }

    @Test
    void submitFeedbackReturnsConfirmationPayload() throws Exception {
        when(recommendationRepository.findByExternalRecommendationId("rec-123")).thenReturn(java.util.Optional.of(sampleRecommendation()));

        mockMvc.perform(post("/recommendations/{recommendationId}/feedback", "rec-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "decision": "accepted",
                                  "reviewer": "analyst@company.com",
                                  "feedback": {"note": "apply today"}
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendationId").value("rec-123"))
                .andExpect(jsonPath("$.status").value("recorded"));

        verify(recommendationFeedbackRepository).save(any(RecommendationFeedback.class));
    }

    @Test
    void submitFeedbackReturnsNotFoundForUnknownRecommendationId() throws Exception {
        when(recommendationRepository.findByExternalRecommendationId("rec-unknown")).thenReturn(java.util.Optional.empty());

        mockMvc.perform(post("/recommendations/rec-unknown/feedback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "decision": "accepted"
                                }
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void submitFeedbackReturnsBadRequestWhenDecisionMissing() throws Exception {
        when(recommendationRepository.findByExternalRecommendationId("rec-123")).thenReturn(java.util.Optional.of(sampleRecommendation()));

        mockMvc.perform(post("/recommendations/{recommendationId}/feedback", "rec-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "reviewer": "analyst@company.com"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void submitFeedbackReturnsBadRequestForMalformedPayload() throws Exception {
        when(recommendationRepository.findByExternalRecommendationId("rec-123")).thenReturn(java.util.Optional.of(sampleRecommendation()));

        mockMvc.perform(post("/recommendations/{recommendationId}/feedback", "rec-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest());
    }

    private Recommendation sampleRecommendation() {
        Recommendation recommendation = new Recommendation();
        recommendation.setId(1L);
        recommendation.setExternalRecommendationId("rec-123");
        recommendation.setRecommendationDate(LocalDate.of(2026, 4, 18));
        recommendation.setStatus("generated");
        recommendation.setConfidenceScore(BigDecimal.valueOf(0.42));
        recommendation.setChannel("google");
        recommendation.setActionType("raise_bid");
        recommendation.setReasonCodesJson("[\"trend_rising\"]");
        recommendation.setRecommendationPayloadJson("""
                {"keyword":"loan app","risk_note":"watch_cpa_drift","recommended_range":{"min":1.05,"max":1.15,"unit":"multiplier"},"evidence_snapshot":{"trend_direction":"rising"}}
                """);
        return recommendation;
    }
}
