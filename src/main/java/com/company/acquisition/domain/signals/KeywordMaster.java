package com.company.acquisition.domain.signals;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "keyword_master")
public class KeywordMaster {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "keyword_id", nullable = false)
    private String keywordId;

    @Column(name = "keyword_text", nullable = false, length = 512)
    private String keywordText;

    @Column(name = "normalized_keyword", length = 512)
    private String normalizedKeyword;

    @Column(name = "raw_keyword_text", length = 512)
    private String rawKeywordText;

    @Column(nullable = false, length = 50)
    private String channel;

    @Column(name = "intent_category", length = 64)
    private String intentCategory;

    @Column(name = "intent_type", length = 64)
    private String intentType;

    @Column(name = "theme", length = 128)
    private String theme;

    @Column(name = "keyword_cluster", length = 128)
    private String keywordCluster;

    @Column(name = "channel_applicability", length = 64)
    private String channelApplicability;

    @Column(name = "status", nullable = false, length = 64)
    private String status;

    @Column(name = "metadata_json", columnDefinition = "json")
    private String metadataJson;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "first_seen_at")
    private OffsetDateTime firstSeenAt;

    @Column(name = "last_seen_at")
    private OffsetDateTime lastSeenAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getKeywordId() {
        return keywordId;
    }

    public void setKeywordId(String keywordId) {
        this.keywordId = keywordId;
    }

    public String getKeywordText() {
        return keywordText;
    }

    public void setKeywordText(String keywordText) {
        this.keywordText = keywordText;
    }

    public String getChannel() {
        return channel;
    }

    public void setChannel(String channel) {
        this.channel = channel;
    }

    public String getNormalizedKeyword() {
        return normalizedKeyword;
    }

    public void setNormalizedKeyword(String normalizedKeyword) {
        this.normalizedKeyword = normalizedKeyword;
    }

    public String getRawKeywordText() {
        return rawKeywordText;
    }

    public void setRawKeywordText(String rawKeywordText) {
        this.rawKeywordText = rawKeywordText;
    }

    public String getIntentCategory() {
        return intentCategory;
    }

    public void setIntentCategory(String intentCategory) {
        this.intentCategory = intentCategory;
    }

    public String getIntentType() {
        return intentType;
    }

    public void setIntentType(String intentType) {
        this.intentType = intentType;
    }

    public String getTheme() {
        return theme;
    }

    public void setTheme(String theme) {
        this.theme = theme;
    }

    public String getKeywordCluster() {
        return keywordCluster;
    }

    public void setKeywordCluster(String keywordCluster) {
        this.keywordCluster = keywordCluster;
    }

    public String getChannelApplicability() {
        return channelApplicability;
    }

    public void setChannelApplicability(String channelApplicability) {
        this.channelApplicability = channelApplicability;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getMetadataJson() {
        return metadataJson;
    }

    public void setMetadataJson(String metadataJson) {
        this.metadataJson = metadataJson;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public OffsetDateTime getFirstSeenAt() {
        return firstSeenAt;
    }

    public void setFirstSeenAt(OffsetDateTime firstSeenAt) {
        this.firstSeenAt = firstSeenAt;
    }

    public OffsetDateTime getLastSeenAt() {
        return lastSeenAt;
    }

    public void setLastSeenAt(OffsetDateTime lastSeenAt) {
        this.lastSeenAt = lastSeenAt;
    }
}
