package com.company.acquisition.domain.acquisition;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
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

    @Column(name = "creative_id")
    private String creativeId;

    @Column(name = "keyword_text_snapshot", length = 512)
    private String keywordTextSnapshot;

    @Column(name = "click_identifier", length = 512)
    private String clickIdentifier;

    @Column(name = "referrer", length = 1024)
    private String referrer;

    @Column(name = "attribution_token", length = 512)
    private String attributionToken;

    @Column(name = "device_platform", length = 128)
    private String devicePlatform;

    @Column(name = "geography", length = 128)
    private String geography;

    @Column(name = "platform_spend", precision = 18, scale = 4)
    private BigDecimal platformSpend;

    @Column(name = "platform_impressions")
    private Long platformImpressions;

    @Column(name = "platform_clicks")
    private Long platformClicks;

    @Column(name = "user_id")
    private String userId;

    @Column(name = "application_id")
    private String applicationId;

    @Column(name = "touch_time", nullable = false)
    private OffsetDateTime touchTime;

    @Column(name = "raw_payload_json", columnDefinition = "json")
    private String rawPayloadJson;

    @Column(name = "ingestion_fingerprint", nullable = false, length = 512)
    private String ingestionFingerprint;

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

    public String getCreativeId() {
        return creativeId;
    }

    public void setCreativeId(String creativeId) {
        this.creativeId = creativeId;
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

    public String getReferrer() {
        return referrer;
    }

    public void setReferrer(String referrer) {
        this.referrer = referrer;
    }

    public String getAttributionToken() {
        return attributionToken;
    }

    public void setAttributionToken(String attributionToken) {
        this.attributionToken = attributionToken;
    }

    public String getDevicePlatform() {
        return devicePlatform;
    }

    public void setDevicePlatform(String devicePlatform) {
        this.devicePlatform = devicePlatform;
    }

    public String getGeography() {
        return geography;
    }

    public void setGeography(String geography) {
        this.geography = geography;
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

    public BigDecimal getPlatformSpend() {
        return platformSpend;
    }

    public void setPlatformSpend(BigDecimal platformSpend) {
        this.platformSpend = platformSpend;
    }

    public Long getPlatformImpressions() {
        return platformImpressions;
    }

    public void setPlatformImpressions(Long platformImpressions) {
        this.platformImpressions = platformImpressions;
    }

    public Long getPlatformClicks() {
        return platformClicks;
    }

    public void setPlatformClicks(Long platformClicks) {
        this.platformClicks = platformClicks;
    }

    public String getRawPayloadJson() {
        return rawPayloadJson;
    }

    public void setRawPayloadJson(String rawPayloadJson) {
        this.rawPayloadJson = rawPayloadJson;
    }

    public String getIngestionFingerprint() {
        return ingestionFingerprint;
    }

    public void setIngestionFingerprint(String ingestionFingerprint) {
        this.ingestionFingerprint = ingestionFingerprint;
    }
}
