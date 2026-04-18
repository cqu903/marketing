package com.company.acquisition.domain.recommendations;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

@Entity
@Table(name = "recommendations")
public class Recommendation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "external_recommendation_id", nullable = false, length = 64)
    private String externalRecommendationId;

    @Column(name = "recommendation_date", nullable = false)
    private LocalDate recommendationDate;

    @Column(nullable = false, length = 50)
    private String channel;

    @Column(name = "keyword_id")
    private String keywordId;

    @Column(name = "action_type", nullable = false, length = 64)
    private String actionType;

    @Column(name = "reason_codes_json", columnDefinition = "json", nullable = false)
    private String reasonCodesJson;

    @Column(name = "recommendation_payload_json", columnDefinition = "json", nullable = false)
    private String recommendationPayloadJson;

    @Column(name = "confidence_score", precision = 5, scale = 4)
    private BigDecimal confidenceScore;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(name = "created_at", insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getExternalRecommendationId() {
        return externalRecommendationId;
    }

    public void setExternalRecommendationId(String externalRecommendationId) {
        this.externalRecommendationId = externalRecommendationId;
    }

    public LocalDate getRecommendationDate() {
        return recommendationDate;
    }

    public void setRecommendationDate(LocalDate recommendationDate) {
        this.recommendationDate = recommendationDate;
    }

    public String getChannel() {
        return channel;
    }

    public void setChannel(String channel) {
        this.channel = channel;
    }

    public String getKeywordId() {
        return keywordId;
    }

    public void setKeywordId(String keywordId) {
        this.keywordId = keywordId;
    }

    public String getActionType() {
        return actionType;
    }

    public void setActionType(String actionType) {
        this.actionType = actionType;
    }

    public String getReasonCodesJson() {
        return reasonCodesJson;
    }

    public void setReasonCodesJson(String reasonCodesJson) {
        this.reasonCodesJson = reasonCodesJson;
    }

    public String getRecommendationPayloadJson() {
        return recommendationPayloadJson;
    }

    public void setRecommendationPayloadJson(String recommendationPayloadJson) {
        this.recommendationPayloadJson = recommendationPayloadJson;
    }

    public BigDecimal getConfidenceScore() {
        return confidenceScore;
    }

    public void setConfidenceScore(BigDecimal confidenceScore) {
        this.confidenceScore = confidenceScore;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
