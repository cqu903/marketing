package com.company.acquisition.domain.acquisition;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "acquisition_touchpoints")
public class AcquisitionTouchpoint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String channel;

    @Column(name = "campaign_id")
    private String campaignId;

    @Column(name = "ad_group_id")
    private String adGroupId;

    @Column(name = "keyword_id")
    private String keywordId;

    @Column(name = "keyword_text_snapshot", length = 512)
    private String keywordTextSnapshot;

    @Column(name = "click_identifier", length = 512)
    private String clickIdentifier;

    @Column(name = "user_id")
    private String userId;

    @Column(name = "application_id")
    private String applicationId;

    @Column(name = "touch_time", nullable = false)
    private OffsetDateTime touchTime;

    @Column(name = "raw_payload_json", columnDefinition = "json")
    private String rawPayloadJson;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getChannel() {
        return channel;
    }

    public void setChannel(String channel) {
        this.channel = channel;
    }

    public String getCampaignId() {
        return campaignId;
    }

    public void setCampaignId(String campaignId) {
        this.campaignId = campaignId;
    }

    public String getAdGroupId() {
        return adGroupId;
    }

    public void setAdGroupId(String adGroupId) {
        this.adGroupId = adGroupId;
    }

    public String getKeywordId() {
        return keywordId;
    }

    public void setKeywordId(String keywordId) {
        this.keywordId = keywordId;
    }

    public String getKeywordTextSnapshot() {
        return keywordTextSnapshot;
    }

    public void setKeywordTextSnapshot(String keywordTextSnapshot) {
        this.keywordTextSnapshot = keywordTextSnapshot;
    }

    public String getClickIdentifier() {
        return clickIdentifier;
    }

    public void setClickIdentifier(String clickIdentifier) {
        this.clickIdentifier = clickIdentifier;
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

    public OffsetDateTime getTouchTime() {
        return touchTime;
    }

    public void setTouchTime(OffsetDateTime touchTime) {
        this.touchTime = touchTime;
    }

    public String getRawPayloadJson() {
        return rawPayloadJson;
    }

    public void setRawPayloadJson(String rawPayloadJson) {
        this.rawPayloadJson = rawPayloadJson;
    }
}
