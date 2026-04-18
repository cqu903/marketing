package com.company.acquisition.domain.signals;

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
@Table(name = "market_signals")
public class MarketSignal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "signal_date", nullable = false)
    private LocalDate signalDate;

    @Column(nullable = false, length = 50)
    private String channel;

    @Column(name = "signal_type", nullable = false, length = 64)
    private String signalType;

    @Column(name = "signal_scope", nullable = false, length = 64)
    private String signalScope;

    @Column(name = "campaign_id")
    private String campaignId;

    @Column(name = "ad_group_id")
    private String adGroupId;

    @Column(name = "keyword_id")
    private String keywordId;

    @Column(nullable = false, precision = 18, scale = 4)
    private BigDecimal spend;

    @Column(nullable = false)
    private long impressions;

    @Column(nullable = false)
    private long clicks;

    @Column(name = "click_through_rate", precision = 10, scale = 6)
    private BigDecimal clickThroughRate;

    @Column(name = "conversion_rate", precision = 10, scale = 6)
    private BigDecimal conversionRate;

    @Column(name = "average_cpc", precision = 18, scale = 6)
    private BigDecimal averageCpc;

    @Column(name = "snapshot_version", length = 128)
    private String snapshotVersion;

    @Column(name = "window_start")
    private OffsetDateTime windowStart;

    @Column(name = "window_end")
    private OffsetDateTime windowEnd;

    @Column(name = "metrics_json", columnDefinition = "json")
    private String metricsJson;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public LocalDate getSignalDate() {
        return signalDate;
    }

    public void setSignalDate(LocalDate signalDate) {
        this.signalDate = signalDate;
    }

    public String getChannel() {
        return channel;
    }

    public void setChannel(String channel) {
        this.channel = channel;
    }

    public String getSignalType() {
        return signalType;
    }

    public void setSignalType(String signalType) {
        this.signalType = signalType;
    }

    public String getSignalScope() {
        return signalScope;
    }

    public void setSignalScope(String signalScope) {
        this.signalScope = signalScope;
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

    public BigDecimal getSpend() {
        return spend;
    }

    public void setSpend(BigDecimal spend) {
        this.spend = spend;
    }

    public long getImpressions() {
        return impressions;
    }

    public void setImpressions(long impressions) {
        this.impressions = impressions;
    }

    public long getClicks() {
        return clicks;
    }

    public void setClicks(long clicks) {
        this.clicks = clicks;
    }

    public BigDecimal getClickThroughRate() {
        return clickThroughRate;
    }

    public void setClickThroughRate(BigDecimal clickThroughRate) {
        this.clickThroughRate = clickThroughRate;
    }

    public BigDecimal getConversionRate() {
        return conversionRate;
    }

    public void setConversionRate(BigDecimal conversionRate) {
        this.conversionRate = conversionRate;
    }

    public BigDecimal getAverageCpc() {
        return averageCpc;
    }

    public void setAverageCpc(BigDecimal averageCpc) {
        this.averageCpc = averageCpc;
    }

    public String getSnapshotVersion() {
        return snapshotVersion;
    }

    public void setSnapshotVersion(String snapshotVersion) {
        this.snapshotVersion = snapshotVersion;
    }

    public OffsetDateTime getWindowStart() {
        return windowStart;
    }

    public void setWindowStart(OffsetDateTime windowStart) {
        this.windowStart = windowStart;
    }

    public OffsetDateTime getWindowEnd() {
        return windowEnd;
    }

    public void setWindowEnd(OffsetDateTime windowEnd) {
        this.windowEnd = windowEnd;
    }

    public String getMetricsJson() {
        return metricsJson;
    }

    public void setMetricsJson(String metricsJson) {
        this.metricsJson = metricsJson;
    }
}
