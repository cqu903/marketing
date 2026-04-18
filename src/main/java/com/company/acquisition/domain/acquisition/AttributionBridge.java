package com.company.acquisition.domain.acquisition;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "attribution_bridges")
public class AttributionBridge {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "touchpoint_id")
    private Long touchpointId;

    @Column(name = "funnel_event_id")
    private Long funnelEventId;

    @Column(name = "user_id")
    private String userId;

    @Column(name = "application_id")
    private String applicationId;

    @Column(name = "loan_id")
    private String loanId;

    @Column(name = "platform_attribution_json", columnDefinition = "json", nullable = false)
    private String platformAttributionJson;

    @Column(name = "internal_attribution_json", columnDefinition = "json", nullable = false)
    private String internalAttributionJson;

    @Column(name = "resolved_at", nullable = false)
    private OffsetDateTime resolvedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getTouchpointId() {
        return touchpointId;
    }

    public void setTouchpointId(Long touchpointId) {
        this.touchpointId = touchpointId;
    }

    public Long getFunnelEventId() {
        return funnelEventId;
    }

    public void setFunnelEventId(Long funnelEventId) {
        this.funnelEventId = funnelEventId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getApplicationId() {
        return applicationId;
    }

    public void setApplicationId(String applicationId) {
        this.applicationId = applicationId;
    }

    public String getLoanId() {
        return loanId;
    }

    public void setLoanId(String loanId) {
        this.loanId = loanId;
    }

    public String getPlatformAttributionJson() {
        return platformAttributionJson;
    }

    public void setPlatformAttributionJson(String platformAttributionJson) {
        this.platformAttributionJson = platformAttributionJson;
    }

    public String getInternalAttributionJson() {
        return internalAttributionJson;
    }

    public void setInternalAttributionJson(String internalAttributionJson) {
        this.internalAttributionJson = internalAttributionJson;
    }

    public OffsetDateTime getResolvedAt() {
        return resolvedAt;
    }

    public void setResolvedAt(OffsetDateTime resolvedAt) {
        this.resolvedAt = resolvedAt;
    }
}
