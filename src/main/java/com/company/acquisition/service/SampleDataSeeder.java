package com.company.acquisition.service;

import com.company.acquisition.domain.acquisition.AcquisitionTouchpoint;
import com.company.acquisition.domain.signals.KeywordMaster;
import com.company.acquisition.repository.AcquisitionTouchpointRepository;
import com.company.acquisition.repository.KeywordMasterRepository;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class SampleDataSeeder {

    private final AcquisitionTouchpointRepository touchpointRepository;
    private final KeywordMasterRepository keywordMasterRepository;

    public SampleDataSeeder(
            AcquisitionTouchpointRepository touchpointRepository,
            KeywordMasterRepository keywordMasterRepository
    ) {
        this.touchpointRepository = touchpointRepository;
        this.keywordMasterRepository = keywordMasterRepository;
    }

    public void seedIfEmpty() {
        seedKeywordsIfEmpty();
        seedTouchpointsIfEmpty();
    }

    public void seedKeywordsIfEmpty() {
        if (keywordMasterRepository.count() != 0) {
            return;
        }
        keywordMasterRepository.saveAll(List.of(
                keyword("loan app", "loan app", "google", "generic", "lending", "web-generic", "web", "priority"),
                keyword("brand term", "brand term", "apple_search_ads", "brand", "brand", "app-defense", "app", "watchlist")
        ));
    }

    public void seedTouchpointsIfEmpty() {
        if (touchpointRepository.count() != 0) {
            return;
        }
        touchpointRepository.saveAll(List.of(
                touchpoint("google", "loan app", "user-1", "app-1"),
                touchpoint("apple_search_ads", "brand term", "user-2", "app-2")
        ));
    }

    private KeywordMaster keyword(
            String keywordId,
            String keywordText,
            String channel,
            String intentCategory,
            String theme,
            String keywordCluster,
            String channelApplicability,
            String status
    ) {
        KeywordMaster keywordMaster = new KeywordMaster();
        keywordMaster.setKeywordId(keywordId);
        keywordMaster.setKeywordText(keywordText);
        keywordMaster.setNormalizedKeyword(SignalService.normalizeKeyword(keywordText));
        keywordMaster.setRawKeywordText(keywordText);
        keywordMaster.setChannel(channel);
        keywordMaster.setIntentCategory(intentCategory);
        keywordMaster.setIntentType(intentCategory);
        keywordMaster.setTheme(theme);
        keywordMaster.setKeywordCluster(keywordCluster);
        keywordMaster.setChannelApplicability(channelApplicability);
        keywordMaster.setStatus(status);
        keywordMaster.setActive(true);
        keywordMaster.setFirstSeenAt(OffsetDateTime.now().minusDays(1));
        keywordMaster.setLastSeenAt(OffsetDateTime.now());
        return keywordMaster;
    }

    private AcquisitionTouchpoint touchpoint(String channel, String keyword, String userId, String applicationId) {
        AcquisitionTouchpoint touchpoint = new AcquisitionTouchpoint();
        touchpoint.setChannel(channel);
        touchpoint.setCampaignId(channel + "-campaign");
        touchpoint.setAdGroupId(channel + "-ad-group");
        touchpoint.setKeywordId(keyword);
        touchpoint.setKeywordTextSnapshot(keyword);
        touchpoint.setUserId(userId);
        touchpoint.setApplicationId(applicationId);
        touchpoint.setTouchTime(OffsetDateTime.now().minusHours(2));
        touchpoint.setPlatformSpend(new BigDecimal("12.50"));
        touchpoint.setPlatformImpressions(120L);
        touchpoint.setPlatformClicks("app-2".equals(applicationId) ? 3L : 2L);
        touchpoint.setRawPayloadJson("{\"seeded\":true}");
        return touchpoint;
    }
}
