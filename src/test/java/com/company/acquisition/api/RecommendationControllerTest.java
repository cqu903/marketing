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
    void listRecommendationsSupportsChannelActionAndKeywordFiltering() throws Exception {
        when(recommendationRepository.findAll(org.mockito.ArgumentMatchers.any(org.springframework.data.domain.Sort.class)))
                .thenReturn(List.of(metaRecommendation(), sampleRecommendation()));

        mockMvc.perform(get("/recommendations")
                        .param("channel", "google")
                        .param("actionType", "raise_bid")
                        .param("keyword", "loan"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].channel").value("google"))
                .andExpect(jsonPath("$.meta.channel").value("google"))
                .andExpect(jsonPath("$.meta.actionType").value("raise_bid"))
                .andExpect(jsonPath("$.meta.keyword").value("loan"));
    }

    @Test
    void listRecommendationsAppliesFilteringBeforePagination() throws Exception {
        when(recommendationRepository.findAll(org.mockito.ArgumentMatchers.any(org.springframework.data.domain.Sort.class)))
                .thenReturn(List.of(metaRecommendation(), sampleRecommendation()));

        mockMvc.perform(get("/recommendations")
                        .param("channel", "google")
                        .param("page", "0")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].recommendationId").value("rec-123"))
                .andExpect(jsonPath("$.meta.totalItems").value(1))
                .andExpect(jsonPath("$.meta.totalPages").value(1));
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

    @Test
    void listFeedbackReturnsRecordedReviewItems() throws Exception {
        RecommendationFeedback feedback = new RecommendationFeedback();
        feedback.setRecommendationId(1L);
        feedback.setDecision("accepted");
        feedback.setReviewer("analyst@company.com");
        feedback.setReviewedAt(java.time.OffsetDateTime.parse("2026-04-18T12:00:00Z"));
        feedback.setFeedbackJson("{\"note\":\"apply today\"}");

        when(recommendationRepository.findByExternalRecommendationId("rec-123"))
                .thenReturn(java.util.Optional.of(sampleRecommendation()));
        when(recommendationFeedbackRepository.findAllByRecommendationIdOrderByReviewedAtDesc(1L))
                .thenReturn(List.of(feedback));

        mockMvc.perform(get("/recommendations/{recommendationId}/feedback", "rec-123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendationId").value("rec-123"))
                .andExpect(jsonPath("$.items[0].decision").value("accepted"))
                .andExpect(jsonPath("$.items[0].feedback.note").value("apply today"));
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

    private Recommendation metaRecommendation() {
        Recommendation recommendation = new Recommendation();
        recommendation.setId(2L);
        recommendation.setExternalRecommendationId("rec-456");
        recommendation.setRecommendationDate(LocalDate.of(2026, 4, 18));
        recommendation.setStatus("generated");
        recommendation.setConfidenceScore(BigDecimal.valueOf(0.55));
        recommendation.setChannel("meta");
        recommendation.setActionType("watch");
        recommendation.setReasonCodesJson("[\"trend_flat\"]");
        recommendation.setRecommendationPayloadJson("""
                {"keyword":"brand term","risk_note":"guardrail_blocked","recommended_range":{"min":1.00,"max":1.00,"unit":"multiplier"},"evidence_snapshot":{"trend_direction":"flat"}}
                """);
        return recommendation;
    }
}
