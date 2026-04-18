package com.company.acquisition.service;

import com.company.acquisition.connectors.AppleSearchAdsClient;
import com.company.acquisition.connectors.GoogleAdsClient;
import com.company.acquisition.connectors.GooglePlayClient;
import com.company.acquisition.connectors.MetaAdsClient;
import com.company.acquisition.domain.acquisition.AcquisitionTouchpoint;
import com.company.acquisition.repository.AcquisitionTouchpointRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class IngestionService {

    private final GoogleAdsClient googleAdsClient;
    private final MetaAdsClient metaAdsClient;
    private final AppleSearchAdsClient appleSearchAdsClient;
    private final GooglePlayClient googlePlayClient;
    private final AcquisitionTouchpointRepository touchpointRepository;
    private final ObjectMapper objectMapper;

    public IngestionService(
            GoogleAdsClient googleAdsClient,
            MetaAdsClient metaAdsClient,
            AppleSearchAdsClient appleSearchAdsClient,
            GooglePlayClient googlePlayClient,
            AcquisitionTouchpointRepository touchpointRepository,
            ObjectMapper objectMapper
    ) {
        this.googleAdsClient = googleAdsClient;
        this.metaAdsClient = metaAdsClient;
        this.appleSearchAdsClient = appleSearchAdsClient;
        this.googlePlayClient = googlePlayClient;
        this.touchpointRepository = touchpointRepository;
        this.objectMapper = objectMapper;
    }

    public void ingestAllChannels() {
        List<AcquisitionTouchpoint> normalized = new ArrayList<>();
        normalized.addAll(normalizeRows("google", googleAdsClient.fetchRows()));
        normalized.addAll(normalizeRows("meta", metaAdsClient.fetchRows()));
        normalized.addAll(normalizeRows("apple_search_ads", appleSearchAdsClient.fetchRows()));
        normalized.addAll(normalizeRows("google_play", googlePlayClient.fetchRows()));

        if (!normalized.isEmpty()) {
            touchpointRepository.saveAll(normalized);
        }
    }

    public void ingestGoogle() {
        List<AcquisitionTouchpoint> normalized = normalizeRows("google", googleAdsClient.fetchRows());

        if (!normalized.isEmpty()) {
            touchpointRepository.saveAll(normalized);
        }
    }

    AcquisitionTouchpoint normalizeGoogleRow(Map<String, String> row) {
        return normalizeRow("google", row);
    }

    private List<AcquisitionTouchpoint> normalizeRows(String channel, List<Map<String, String>> rows) {
        return rows.stream()
                .map(row -> normalizeRow(channel, row))
                .collect(Collectors.toList());
    }

    private AcquisitionTouchpoint normalizeRow(String channel, Map<String, String> row) {
        AcquisitionTouchpoint touchpoint = new AcquisitionTouchpoint();
        touchpoint.setChannel(channel);
        touchpoint.setCampaignId(row.get("campaign_id"));
        touchpoint.setAdGroupId(row.get("ad_group_id"));
        touchpoint.setKeywordId(row.get("keyword_id"));
        touchpoint.setCreativeId(row.get("creative_id"));
        touchpoint.setClickIdentifier(row.get("click_identifier"));
        touchpoint.setReferrer(row.get("referrer"));
        touchpoint.setAttributionToken(row.get("attribution_token"));
        touchpoint.setDevicePlatform(row.get("device_platform"));
        touchpoint.setGeography(row.get("geography"));
        touchpoint.setKeywordTextSnapshot(row.get("keyword_text"));
        touchpoint.setTouchTime(OffsetDateTime.parse(row.get("touch_time")));
        touchpoint.setRawPayloadJson(toJson(row));
        return touchpoint;
    }

    private String toJson(Map<String, String> row) {
        try {
            return objectMapper.writeValueAsString(row);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to serialize ingestion payload", exception);
        }
    }
}
