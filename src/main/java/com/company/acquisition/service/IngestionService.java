package com.company.acquisition.service;

import com.company.acquisition.connectors.AppleSearchAdsClient;
import com.company.acquisition.connectors.GoogleAdsClient;
import com.company.acquisition.connectors.GooglePlayClient;
import com.company.acquisition.connectors.MetaAdsClient;
import com.company.acquisition.domain.acquisition.AcquisitionTouchpoint;
import com.company.acquisition.repository.AcquisitionTouchpointRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.time.format.DateTimeParseException;
import org.springframework.stereotype.Service;

@Service
public class IngestionService {

    private static final Map<String, ChannelFieldMapping> FIELD_MAPPINGS = Map.of(
            "google",
            new ChannelFieldMapping(
                    List.of("campaign_id"),
                    List.of("ad_group_id"),
                    List.of("keyword_id"),
                    List.of("creative_id"),
                    List.of("click_identifier", "gclid"),
                    List.of("referrer", "final_url"),
                    List.of("attribution_token"),
                    List.of("device_platform", "device"),
                    List.of("geography", "geo"),
                    List.of("keyword_text"),
                    List.of("spend", "cost_micros"),
                    List.of("impressions"),
                    List.of("clicks"),
                    List.of("touch_time")
            ),
            "meta",
            new ChannelFieldMapping(
                    List.of("campaign_id", "campaignId"),
                    List.of("ad_group_id", "ad_set_id", "adSetId"),
                    List.of("keyword_id", "ad_id", "adId"),
                    List.of("creative_id"),
                    List.of("click_identifier", "fbclid"),
                    List.of("referrer", "landing_page_url"),
                    List.of("attribution_token"),
                    List.of("device_platform", "publisher_platform"),
                    List.of("geography", "country"),
                    List.of("keyword_text", "keyword_text_snapshot"),
                    List.of("spend"),
                    List.of("impressions"),
                    List.of("clicks"),
                    List.of("touch_time")
            ),
            "apple_search_ads",
            new ChannelFieldMapping(
                    List.of("campaign_id", "campaignId"),
                    List.of("ad_group_id", "adGroupId"),
                    List.of("keyword_id", "keywordId"),
                    List.of("creative_id", "creativeSetId"),
                    List.of("click_identifier", "tapId"),
                    List.of("referrer"),
                    List.of("attribution_token", "orgId"),
                    List.of("device_platform", "deviceClass"),
                    List.of("geography", "countryOrRegion"),
                    List.of("keyword_text", "keyword"),
                    List.of("localSpend", "spend"),
                    List.of("impressions"),
                    List.of("taps", "clicks"),
                    List.of("touch_time", "touchTime")
            ),
            "google_play",
            new ChannelFieldMapping(
                    List.of("campaign_id", "campaign"),
                    List.of("ad_group_id", "adGroup"),
                    List.of("keyword_id", "keyword"),
                    List.of("creative_id", "creativeAssetId"),
                    List.of("click_identifier", "gclid"),
                    List.of("referrer"),
                    List.of("attribution_token", "installReferrer"),
                    List.of("device_platform", "devicePlatform"),
                    List.of("geography", "storeCountry"),
                    List.of("keyword_text", "searchTerm"),
                    List.of("cost", "spend"),
                    List.of("impressions"),
                    List.of("clicks"),
                    List.of("touch_time", "eventTime")
            )
    );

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

    public IngestionReport ingestAllChannels() {
        List<AcquisitionTouchpoint> normalized = new ArrayList<>();
        List<String> emptyChannels = new ArrayList<>();
        List<IngestionValidationError> validationErrors = new ArrayList<>();

        IngestionChannelResult googleResult = ingestChannel("google", googleAdsClient.fetchRows());
        IngestionChannelResult metaResult = ingestChannel("meta", metaAdsClient.fetchRows());
        IngestionChannelResult appleResult = ingestChannel("apple_search_ads", appleSearchAdsClient.fetchRows());
        IngestionChannelResult googlePlayResult = ingestChannel("google_play", googlePlayClient.fetchRows());

        normalized.addAll(googleResult.touchpoints());
        normalized.addAll(metaResult.touchpoints());
        normalized.addAll(appleResult.touchpoints());
        normalized.addAll(googlePlayResult.touchpoints());
        emptyChannels.addAll(googleResult.emptyChannels());
        emptyChannels.addAll(metaResult.emptyChannels());
        emptyChannels.addAll(appleResult.emptyChannels());
        emptyChannels.addAll(googlePlayResult.emptyChannels());
        validationErrors.addAll(googleResult.validationErrors());
        validationErrors.addAll(metaResult.validationErrors());
        validationErrors.addAll(appleResult.validationErrors());
        validationErrors.addAll(googlePlayResult.validationErrors());

        normalized = filterNewTouchpoints(normalized);

        if (!normalized.isEmpty()) {
            touchpointRepository.saveAll(normalized);
        }
        return new IngestionReport(normalized.size(), List.copyOf(emptyChannels), List.copyOf(validationErrors));
    }

    public void ingestGoogle() {
        List<AcquisitionTouchpoint> normalized = ingestChannel("google", googleAdsClient.fetchRows()).touchpoints();
        normalized = filterNewTouchpoints(normalized);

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

    private IngestionChannelResult ingestChannel(String channel, List<Map<String, String>> rows) {
        if (rows == null || rows.isEmpty()) {
            return new IngestionChannelResult(List.of(), List.of(channel), List.of());
        }

        List<AcquisitionTouchpoint> touchpoints = new ArrayList<>();
        List<IngestionValidationError> validationErrors = new ArrayList<>();
        for (int index = 0; index < rows.size(); index++) {
            Map<String, String> row = rows.get(index);
            try {
                touchpoints.add(normalizeRow(channel, row));
            } catch (IllegalArgumentException exception) {
                validationErrors.add(new IngestionValidationError(channel, index, exception.getMessage()));
            }
        }
        return new IngestionChannelResult(touchpoints, List.of(), validationErrors);
    }

    private List<AcquisitionTouchpoint> filterNewTouchpoints(List<AcquisitionTouchpoint> normalized) {
        Map<String, AcquisitionTouchpoint> deduplicated = new LinkedHashMap<>();
        for (AcquisitionTouchpoint touchpoint : normalized) {
            deduplicated.putIfAbsent(touchpoint.getIngestionFingerprint(), touchpoint);
        }

        Set<String> fingerprints = new LinkedHashSet<>(deduplicated.keySet());
        if (fingerprints.isEmpty()) {
            return List.of();
        }

        Set<String> existingFingerprints = Optional.ofNullable(
                touchpointRepository.findExistingIngestionFingerprints(fingerprints)
        ).orElse(Set.of());
        return deduplicated.values().stream()
                .filter(touchpoint -> !existingFingerprints.contains(touchpoint.getIngestionFingerprint()))
                .toList();
    }

    private AcquisitionTouchpoint normalizeRow(String channel, Map<String, String> row) {
        ChannelFieldMapping fieldMapping = FIELD_MAPPINGS.getOrDefault(channel, ChannelFieldMapping.defaultMapping());
        AcquisitionTouchpoint touchpoint = new AcquisitionTouchpoint();
        touchpoint.setChannel(channel);
        touchpoint.setCampaignId(fieldMapping.read(row, fieldMapping.campaignIdKeys()));
        touchpoint.setAdGroupId(fieldMapping.read(row, fieldMapping.adGroupIdKeys()));
        touchpoint.setKeywordId(fieldMapping.read(row, fieldMapping.keywordIdKeys()));
        touchpoint.setCreativeId(fieldMapping.read(row, fieldMapping.creativeIdKeys()));
        touchpoint.setClickIdentifier(fieldMapping.read(row, fieldMapping.clickIdentifierKeys()));
        touchpoint.setReferrer(fieldMapping.read(row, fieldMapping.referrerKeys()));
        touchpoint.setAttributionToken(fieldMapping.read(row, fieldMapping.attributionTokenKeys()));
        touchpoint.setDevicePlatform(fieldMapping.read(row, fieldMapping.devicePlatformKeys()));
        touchpoint.setGeography(fieldMapping.read(row, fieldMapping.geographyKeys()));
        touchpoint.setKeywordTextSnapshot(fieldMapping.read(row, fieldMapping.keywordTextKeys()));
        touchpoint.setPlatformSpend(parseDecimal(row, fieldMapping.spendKeys(), "spend"));
        touchpoint.setPlatformImpressions(parseLong(row, fieldMapping.impressionKeys(), "impressions"));
        touchpoint.setPlatformClicks(parseLong(row, fieldMapping.clickKeys(), "clicks"));
        String touchTimeValue = fieldMapping.readRequired(row, fieldMapping.touchTimeKeys(), "touch_time");
        try {
            touchpoint.setTouchTime(OffsetDateTime.parse(touchTimeValue));
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("Invalid touch_time value '" + touchTimeValue + "'", exception);
        }
        touchpoint.setRawPayloadJson(toJson(row));
        touchpoint.setIngestionFingerprint(buildIngestionFingerprint(touchpoint));
        return touchpoint;
    }

    public record IngestionReport(
            long persistedCount,
            List<String> emptyChannels,
            List<IngestionValidationError> validationErrors
    ) {
    }

    public record IngestionValidationError(String channel, int rowIndex, String reason) {
    }

    private record IngestionChannelResult(
            List<AcquisitionTouchpoint> touchpoints,
            List<String> emptyChannels,
            List<IngestionValidationError> validationErrors
    ) {
    }

    static String buildIngestionFingerprint(AcquisitionTouchpoint touchpoint) {
        return String.join(
                "|",
                valueOrEmpty(touchpoint.getChannel()),
                valueOrEmpty(touchpoint.getCampaignId()),
                valueOrEmpty(touchpoint.getAdGroupId()),
                valueOrEmpty(touchpoint.getKeywordId()),
                valueOrEmpty(touchpoint.getCreativeId()),
                valueOrEmpty(touchpoint.getClickIdentifier()),
                valueOrEmpty(touchpoint.getAttributionToken()),
                Objects.requireNonNull(touchpoint.getTouchTime(), "touchTime is required").toString()
        );
    }

    private static String valueOrEmpty(String value) {
        return value == null ? "" : value;
    }

    private String toJson(Map<String, String> row) {
        try {
            return objectMapper.writeValueAsString(row);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to serialize ingestion payload", exception);
        }
    }

    private BigDecimal parseDecimal(Map<String, String> row, List<String> keys, String fieldName) {
        String value = firstPresent(row, keys);
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(value.trim());
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Invalid " + fieldName + " value '" + value + "'", exception);
        }
    }

    private Long parseLong(Map<String, String> row, List<String> keys, String fieldName) {
        String value = firstPresent(row, keys);
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Invalid " + fieldName + " value '" + value + "'", exception);
        }
    }

    private String firstPresent(Map<String, String> row, List<String> keys) {
        for (String key : keys) {
            String value = row.get(key);
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private record ChannelFieldMapping(
            List<String> campaignIdKeys,
            List<String> adGroupIdKeys,
            List<String> keywordIdKeys,
            List<String> creativeIdKeys,
            List<String> clickIdentifierKeys,
            List<String> referrerKeys,
            List<String> attributionTokenKeys,
            List<String> devicePlatformKeys,
            List<String> geographyKeys,
            List<String> keywordTextKeys,
            List<String> spendKeys,
            List<String> impressionKeys,
            List<String> clickKeys,
            List<String> touchTimeKeys
    ) {

        private static ChannelFieldMapping defaultMapping() {
            return new ChannelFieldMapping(
                    List.of("campaign_id"),
                    List.of("ad_group_id"),
                    List.of("keyword_id"),
                    List.of("creative_id"),
                    List.of("click_identifier"),
                    List.of("referrer"),
                    List.of("attribution_token"),
                    List.of("device_platform"),
                    List.of("geography"),
                    List.of("keyword_text"),
                    List.of("spend"),
                    List.of("impressions"),
                    List.of("clicks"),
                    List.of("touch_time")
            );
        }

        private String read(Map<String, String> row, List<String> candidateKeys) {
            return candidateKeys.stream()
                    .filter(row::containsKey)
                    .map(row::get)
                    .filter(value -> value != null && !value.isBlank())
                    .findFirst()
                    .orElse(null);
        }

        private String readRequired(Map<String, String> row, List<String> candidateKeys, String fieldName) {
            String value = read(row, candidateKeys);
            if (value == null) {
                throw new IllegalArgumentException("Missing required field '" + fieldName + "'");
            }
            return value;
        }
    }
}
