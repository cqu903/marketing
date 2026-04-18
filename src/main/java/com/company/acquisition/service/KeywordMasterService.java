package com.company.acquisition.service;

import com.company.acquisition.domain.acquisition.AcquisitionTouchpoint;
import com.company.acquisition.domain.signals.KeywordMaster;
import com.company.acquisition.repository.AcquisitionTouchpointRepository;
import com.company.acquisition.repository.KeywordMasterRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class KeywordMasterService {

    private static final Set<String> HIGH_INTENT_TOKENS = Set.of("loan", "loans", "lending", "cash", "borrow", "credit", "advance", "app");
    private static final Set<String> COMPETITOR_TOKENS = Set.of("moneylion", "sofi", "creditninja", "upstart", "lendingclub");
    private static final Set<String> BRAND_TOKENS = Set.of("brand", "company", "ralph");
    private static final Set<String> DEFENSE_TOKENS = Set.of("app", "login", "official", "site", "website", "download");
    private static final Set<String> EXPLORATORY_TOKENS = Set.of("how", "what", "why", "guide", "tips", "before", "improve", "best");
    private static final Set<String> NEGATIVE_TOKENS = Set.of(
            "customer", "service", "support", "complaint", "complaints", "review", "reviews", "job", "jobs", "career", "careers"
    );
    private static final Set<String> MANAGED_KEYWORD_STATUSES = Set.of(
            "watchlist", "priority", "experimental", "negative_candidate"
    );

    private final AcquisitionTouchpointRepository touchpointRepository;
    private final KeywordMasterRepository keywordMasterRepository;
    private final ObjectMapper objectMapper;

    public KeywordMasterService(
            AcquisitionTouchpointRepository touchpointRepository,
            KeywordMasterRepository keywordMasterRepository,
            ObjectMapper objectMapper
    ) {
        this.touchpointRepository = touchpointRepository;
        this.keywordMasterRepository = keywordMasterRepository;
        this.objectMapper = objectMapper;
    }

    public List<KeywordMaster> refreshFromTouchpoints() {
        Map<String, List<AcquisitionTouchpoint>> groupedTouchpoints = touchpointRepository.findAll().stream()
                .filter(touchpoint -> touchpoint.getKeywordTextSnapshot() != null)
                .filter(touchpoint -> !SignalService.normalizeKeyword(touchpoint.getKeywordTextSnapshot()).isBlank())
                .collect(Collectors.groupingBy(
                        touchpoint -> SignalService.normalizeKeyword(touchpoint.getKeywordTextSnapshot()),
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        if (groupedTouchpoints.isEmpty()) {
            return List.of();
        }

        List<KeywordMaster> keywordMasters = groupedTouchpoints.entrySet().stream()
                .map(entry -> mergeKeywordMaster(entry.getKey(), entry.getValue()))
                .toList();

        return keywordMasterRepository.saveAll(keywordMasters);
    }

    private KeywordMaster mergeKeywordMaster(String normalizedKeyword, List<AcquisitionTouchpoint> touchpoints) {
        KeywordMaster keywordMaster = keywordMasterRepository.findByNormalizedKeyword(normalizedKeyword)
                .orElseGet(KeywordMaster::new);
        AcquisitionTouchpoint latestTouchpoint = touchpoints.stream()
                .filter(touchpoint -> touchpoint.getTouchTime() != null)
                .max(Comparator.comparing(AcquisitionTouchpoint::getTouchTime))
                .orElse(touchpoints.getFirst());
        OffsetDateTime firstSeenAt = touchpoints.stream()
                .map(AcquisitionTouchpoint::getTouchTime)
                .filter(Objects::nonNull)
                .min(OffsetDateTime::compareTo)
                .orElse(null);
        OffsetDateTime lastSeenAt = touchpoints.stream()
                .map(AcquisitionTouchpoint::getTouchTime)
                .filter(Objects::nonNull)
                .max(OffsetDateTime::compareTo)
                .orElse(null);
        String representativeText = latestTouchpoint.getKeywordTextSnapshot() == null
                ? normalizedKeyword
                : latestTouchpoint.getKeywordTextSnapshot().trim();

        KeywordClassification classification = classify(normalizedKeyword);
        String channelApplicability = resolveChannelApplicability(keywordMaster.getChannelApplicability(), touchpoints);

        keywordMaster.setKeywordId(normalizedKeyword);
        keywordMaster.setKeywordText(normalizedKeyword);
        keywordMaster.setNormalizedKeyword(normalizedKeyword);
        keywordMaster.setRawKeywordText(representativeText);
        keywordMaster.setChannel(latestTouchpoint.getChannel());
        keywordMaster.setIntentCategory(classification.intentCategory());
        keywordMaster.setIntentType(classification.intentType());
        keywordMaster.setTheme(classification.theme());
        keywordMaster.setKeywordCluster(classification.keywordCluster());
        keywordMaster.setChannelApplicability(channelApplicability);
        keywordMaster.setStatus(resolveStatus(keywordMaster.getStatus(), classification));
        keywordMaster.setMetadataJson(writeMetadata(normalizedKeyword, touchpoints, classification));
        keywordMaster.setActive(true);
        keywordMaster.setFirstSeenAt(resolveFirstSeen(keywordMaster.getFirstSeenAt(), firstSeenAt));
        keywordMaster.setLastSeenAt(resolveLastSeen(keywordMaster.getLastSeenAt(), lastSeenAt));
        return keywordMaster;
    }

    private KeywordClassification classify(String normalizedKeyword) {
        List<String> tokens = List.of(normalizedKeyword.split(" "));
        boolean hasBrandToken = tokens.stream().anyMatch(BRAND_TOKENS::contains);
        boolean hasDefenseToken = tokens.stream().anyMatch(DEFENSE_TOKENS::contains);
        boolean hasCompetitorToken = tokens.stream().anyMatch(COMPETITOR_TOKENS::contains)
                || normalizedKeyword.contains(" vs ")
                || normalizedKeyword.contains(" compare ")
                || normalizedKeyword.contains(" alternative ");
        boolean hasExploratoryToken = tokens.stream().anyMatch(EXPLORATORY_TOKENS::contains);
        boolean hasHighIntentToken = tokens.stream().anyMatch(HIGH_INTENT_TOKENS::contains);
        boolean hasNegativeToken = tokens.stream().anyMatch(NEGATIVE_TOKENS::contains);

        if (hasNegativeToken) {
            return new KeywordClassification("negative", "negative_candidate", "exclusion", "negative-candidate");
        }

        if (hasBrandToken && hasDefenseToken) {
            return new KeywordClassification("defense", "brand_defense", "brand", "brand-defense");
        }
        if (hasBrandToken && tokens.size() == 1) {
            return new KeywordClassification("brand", "brand_core", "brand", "brand-core");
        }
        if (hasBrandToken) {
            return new KeywordClassification("brand", "brand_defense", "brand", "brand-core");
        }
        if (hasCompetitorToken) {
            return new KeywordClassification("competitor", "competitor_conquest", "competition", "competitor-watch");
        }
        if (hasExploratoryToken && tokens.size() >= 4) {
            return new KeywordClassification("exploratory", "exploratory_long_tail", "discovery", "exploratory-long-tail");
        }
        if (hasHighIntentToken) {
            return new KeywordClassification("generic", "high_intent_generic", "lending", "generic-high-intent");
        }
        return new KeywordClassification("exploratory", "exploratory_long_tail", "discovery", "exploratory-long-tail");
    }

    private String resolveChannelApplicability(String existingChannelApplicability, List<AcquisitionTouchpoint> touchpoints) {
        boolean web = "web".equals(existingChannelApplicability) || "web_and_app".equals(existingChannelApplicability)
                || touchpoints.stream()
                .map(AcquisitionTouchpoint::getChannel)
                .filter(Objects::nonNull)
                .map(channel -> channel.toLowerCase(Locale.ROOT))
                .anyMatch(channel -> channel.equals("google") || channel.equals("meta"));
        boolean app = "app".equals(existingChannelApplicability) || "web_and_app".equals(existingChannelApplicability)
                || touchpoints.stream()
                .map(AcquisitionTouchpoint::getChannel)
                .filter(Objects::nonNull)
                .map(channel -> channel.toLowerCase(Locale.ROOT))
                .anyMatch(channel -> channel.equals("apple_search_ads") || channel.equals("google_play"));
        if (web && app) {
            return "web_and_app";
        }
        if (app) {
            return "app";
        }
        return "web";
    }

    private String resolveStatus(String existingStatus, KeywordClassification classification) {
        if (existingStatus != null && !existingStatus.isBlank()) {
            String normalizedExistingStatus = existingStatus.trim().toLowerCase(Locale.ROOT);
            if (MANAGED_KEYWORD_STATUSES.contains(normalizedExistingStatus)) {
                return normalizedExistingStatus;
            }
        }

        return switch (classification.intentCategory()) {
            case "brand", "defense", "competitor" -> "watchlist";
            case "generic" -> "priority";
            case "negative" -> "negative_candidate";
            default -> "experimental";
        };
    }

    private String writeMetadata(
            String normalizedKeyword,
            List<AcquisitionTouchpoint> touchpoints,
            KeywordClassification classification
    ) {
        Set<String> rawVariants = touchpoints.stream()
                .map(AcquisitionTouchpoint::getKeywordTextSnapshot)
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(value -> !value.isBlank())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Set<String> observedChannels = touchpoints.stream()
                .map(AcquisitionTouchpoint::getChannel)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Map<String, Object> metadata = Map.of(
                "normalized_keyword", normalizedKeyword,
                "raw_variants", rawVariants,
                "observed_channels", observedChannels,
                "touchpoint_count", touchpoints.size(),
                "intent_type", classification.intentType()
        );
        try {
            return objectMapper.writeValueAsString(metadata);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to serialize keyword master metadata", exception);
        }
    }

    private OffsetDateTime resolveFirstSeen(OffsetDateTime existing, OffsetDateTime candidate) {
        if (existing == null) {
            return candidate;
        }
        if (candidate == null) {
            return existing;
        }
        return candidate.isBefore(existing) ? candidate : existing;
    }

    private OffsetDateTime resolveLastSeen(OffsetDateTime existing, OffsetDateTime candidate) {
        if (existing == null) {
            return candidate;
        }
        if (candidate == null) {
            return existing;
        }
        return candidate.isAfter(existing) ? candidate : existing;
    }

    private record KeywordClassification(
            String intentCategory,
            String intentType,
            String theme,
            String keywordCluster
    ) {
    }
}
