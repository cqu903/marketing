package com.company.acquisition.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

import com.company.acquisition.domain.acquisition.AttributionBridge;
import com.company.acquisition.domain.acquisition.AcquisitionTouchpoint;
import com.company.acquisition.domain.signals.KeywordMaster;
import com.company.acquisition.domain.signals.MarketSignal;
import com.company.acquisition.jobs.BuildSignalsJob;
import com.company.acquisition.jobs.GenerateRecommendationsJob;
import com.company.acquisition.repository.AcquisitionTouchpointRepository;
import com.company.acquisition.repository.AttributionBridgeRepository;
import com.company.acquisition.repository.KeywordMasterRepository;
import com.company.acquisition.repository.MarketSignalRepository;
import com.company.acquisition.repository.RecommendationRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class RecommendationServiceTest {

    @Test
    void generateRecommendationRaiseBidIncludesExplanationAndStableMetadata() {
        var recommendation = RecommendationService.generateRecommendation(
                "google",
                "loan app",
                new ScoringService.ScoreResult(0.7, 0.6, 0.42, true),
                Map.of("trend_direction", "rising", "competition_pressure", "medium")
        );

        assertThat(recommendation.recommendationId()).isNotBlank();
        assertThat(recommendation.recommendationDate()).isEqualTo(LocalDate.now());
        assertThat(recommendation.status()).isEqualTo("generated");
        assertThat(recommendation.confidenceScore()).isEqualTo(0.42);

        assertThat(recommendation.channel()).isEqualTo("google");
        assertThat(recommendation.keyword()).isEqualTo("loan app");
        assertThat(recommendation.actionType()).isEqualTo("raise_bid");
        assertThat(recommendation.recommendedRange())
                .containsOnlyKeys("min", "max", "unit")
                .containsEntry("unit", "multiplier")
                .containsEntry("min", 1.05)
                .containsEntry("max", 1.15);
        assertThat(recommendation.reasonCodes()).containsExactly("trend_rising");
        assertThat(recommendation.evidenceSnapshot()).containsEntry("trend_direction", "rising");
        assertThat(recommendation.riskNote()).isEqualTo("watch_cpa_drift");
    }

    @Test
    void generateRecommendationWatchBranchUsesFlatReasonAndNeutralRange() {
        var recommendation = RecommendationService.generateRecommendation(
                "meta",
                "instant loan",
                new ScoringService.ScoreResult(0.7, 0.6, 0.39, true),
                Map.of("trend_direction", "flat", "competition_pressure", "high")
        );

        assertThat(recommendation.actionType()).isEqualTo("watch");
        assertThat(recommendation.reasonCodes()).containsExactly("trend_flat");
        assertThat(recommendation.recommendedRange())
                .containsOnlyKeys("min", "max", "unit")
                .containsEntry("unit", "multiplier")
                .containsEntry("min", 1.00)
                .containsEntry("max", 1.00);
        assertThat(recommendation.status()).isEqualTo("generated");
        assertThat(recommendation.confidenceScore()).isEqualTo(0.39);
    }

    @Test
    void generateRecommendationUsesAppActionForAppChannels() {
        var recommendation = RecommendationService.generateRecommendation(
                "apple_search_ads",
                "loan app",
                new ScoringService.ScoreResult(0.7, 0.8, 0.56, true),
                Map.of("trend_direction", "rising", "competition_pressure", "medium")
        );

        assertThat(recommendation.actionType()).isEqualTo("scale_app_bid");
        assertThat(recommendation.recommendedRange()).containsEntry("min", 1.10);
        assertThat(recommendation.recommendedRange()).containsEntry("max", 1.25);
    }

    @Test
    void generateRecommendationUsesDeterministicIdForSameSnapshotInputs() {
        ScoringService.ScoreResult score = new ScoringService.ScoreResult(0.7, 0.8, 0.56, true);
        Map<String, Object> signals = Map.of(
                "trend_direction", "rising",
                "signal_date", LocalDate.of(2026, 4, 18).toString(),
                "snapshot_version", "2026-04-12_2026-04-18"
        );

        var first = RecommendationService.generateRecommendation("google", "loan app", score, signals);
        var second = RecommendationService.generateRecommendation("google", "loan app", score, signals);

        assertThat(first.recommendationId()).isEqualTo(second.recommendationId());
    }

    @Test
    void generateRecommendationUsesDifferentThresholdsAcrossChannelsForSameScore() {
        ScoringService.ScoreResult sameScore = new ScoringService.ScoreResult(0.7, 0.65, 0.455, true);
        Map<String, Object> signals = Map.of("trend_direction", "rising", "competition_pressure", "medium");

        var googleRecommendation = RecommendationService.generateRecommendation(
                "google",
                "loan app",
                sameScore,
                signals
        );
        var metaRecommendation = RecommendationService.generateRecommendation(
                "meta",
                "loan app",
                sameScore,
                signals
        );
        var googlePlayRecommendation = RecommendationService.generateRecommendation(
                "google_play",
                "loan app",
                sameScore,
                signals
        );

        assertThat(googleRecommendation.actionType()).isEqualTo("raise_bid");
        assertThat(metaRecommendation.actionType()).isEqualTo("watch");
        assertThat(googlePlayRecommendation.actionType()).isEqualTo("scale_app_bid");
    }

    @Test
    void generateRecommendationUsesMetaSpecificBidRangeWhenEligible() {
        var recommendation = RecommendationService.generateRecommendation(
                "meta",
                "loan app",
                new ScoringService.ScoreResult(0.8, 0.8, 0.64, true),
                Map.of("trend_direction", "rising", "competition_pressure", "medium")
        );

        assertThat(recommendation.actionType()).isEqualTo("raise_bid");
        assertThat(recommendation.recommendedRange()).containsEntry("min", 1.03);
        assertThat(recommendation.recommendedRange()).containsEntry("max", 1.10);
    }

    @Test
    void buildSignalsJobExposesLatestSignalSnapshot() {
        MarketSignalRepository marketSignalRepository = Mockito.mock(MarketSignalRepository.class);
        when(marketSignalRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        AcquisitionTouchpointRepository touchpointRepository = Mockito.mock(AcquisitionTouchpointRepository.class);
        AttributionBridgeRepository attributionBridgeRepository = Mockito.mock(AttributionBridgeRepository.class);
        when(touchpointRepository.findAll()).thenReturn(List.of(signalTouchpoint("google", "loan app", "app-1")));
        when(attributionBridgeRepository.findAll()).thenReturn(List.of(signalBridge("app-1", "loan-1")));
        BuildSignalsJob job = new BuildSignalsJob(
                marketSignalRepository,
                new SignalService(touchpointRepository, attributionBridgeRepository)
        );

        job.buildSignals();

        Map<String, Object> latestSnapshot = BuildSignalsJob.latestSignalSnapshot();
        assertThat(latestSnapshot).containsKey("google::loan app");
    }

    @Test
    void generateRecommendationsJobExposesLatestRecommendations() {
        RecommendationRepository recommendationRepository = Mockito.mock(RecommendationRepository.class);
        when(recommendationRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        MarketSignalRepository marketSignalRepository = Mockito.mock(MarketSignalRepository.class);
        KeywordMasterRepository keywordMasterRepository = Mockito.mock(KeywordMasterRepository.class);
        when(marketSignalRepository.findAll()).thenReturn(List.of(risingMarketSignal("google", "loan app", 2)));
        when(keywordMasterRepository.findByKeywordId("loan app")).thenReturn(java.util.Optional.of(keywordMaster("loan app", "generic")));
        GenerateRecommendationsJob job = new GenerateRecommendationsJob(
                recommendationRepository,
                new RecommendationService(marketSignalRepository, keywordMasterRepository, new ObjectMapper())
        );

        job.generateDaily();

        List<RecommendationService.RecommendationResult> latest = GenerateRecommendationsJob.latestRecommendations();
        assertThat(latest).hasSize(1);
        assertThat(latest.getFirst().recommendationId()).isNotBlank();
        assertThat(latest.getFirst().status()).isEqualTo("generated");
        assertThat(latest.getFirst().keyword()).isEqualTo("loan app");
    }

    @Test
    void generateDailyRecommendationsBuildsResultsFromStoredSignalsAndKeywordPolicy() {
        MarketSignalRepository marketSignalRepository = Mockito.mock(MarketSignalRepository.class);
        KeywordMasterRepository keywordMasterRepository = Mockito.mock(KeywordMasterRepository.class);
        RecommendationService recommendationService = new RecommendationService(
                marketSignalRepository,
                keywordMasterRepository,
                new ObjectMapper()
        );

        when(marketSignalRepository.findAll()).thenReturn(List.of(
                risingMarketSignal("google", "loan app", 2),
                risingMarketSignal("apple_search_ads", "brand term", 1)
        ));
        when(keywordMasterRepository.findByKeywordId("loan app"))
                .thenReturn(java.util.Optional.of(keywordMaster("loan app", "generic")));
        when(keywordMasterRepository.findByKeywordId("brand term"))
                .thenReturn(java.util.Optional.of(keywordMaster("brand term", "brand")));

        List<RecommendationService.RecommendationResult> results = recommendationService.generateDailyRecommendations();

        assertThat(results).hasSize(2);
        assertThat(results).extracting(RecommendationService.RecommendationResult::channel)
                .containsExactly("google", "apple_search_ads");
        assertThat(results).extracting(RecommendationService.RecommendationResult::actionType)
                .containsExactly("raise_bid", "watch");
    }

    @Test
    void generateDailyRecommendationsBlocksNegativeCandidateKeywordsUsingKeywordMasterStatus() {
        MarketSignalRepository marketSignalRepository = Mockito.mock(MarketSignalRepository.class);
        KeywordMasterRepository keywordMasterRepository = Mockito.mock(KeywordMasterRepository.class);
        RecommendationService recommendationService = new RecommendationService(
                marketSignalRepository,
                keywordMasterRepository,
                new ObjectMapper()
        );

        when(marketSignalRepository.findAll()).thenReturn(List.of(
                risingMarketSignal("google", "customer service loan", 2)
        ));
        when(keywordMasterRepository.findByKeywordId("customer service loan"))
                .thenReturn(java.util.Optional.of(keywordMaster("customer service loan", "negative", "negative_candidate")));

        List<RecommendationService.RecommendationResult> results = recommendationService.generateDailyRecommendations();

        assertThat(results).hasSize(1);
        assertThat(results.getFirst().actionType()).isEqualTo("watch");
        assertThat(results.getFirst().riskNote()).isEqualTo("negative_keyword_candidate");
        assertThat(results.getFirst().evidenceSnapshot())
                .containsEntry("keyword_status", "negative_candidate")
                .containsEntry("keyword_class", "negative");
    }

    @Test
    void generateDailyRecommendationsUsesKeywordMasterClassForCompetitorConstraints() {
        MarketSignalRepository marketSignalRepository = Mockito.mock(MarketSignalRepository.class);
        KeywordMasterRepository keywordMasterRepository = Mockito.mock(KeywordMasterRepository.class);
        RecommendationService recommendationService = new RecommendationService(
                marketSignalRepository,
                keywordMasterRepository,
                new ObjectMapper()
        );

        when(marketSignalRepository.findAll()).thenReturn(List.of(
                risingMarketSignal("google", "moneylion alternative", 2)
        ));
        when(keywordMasterRepository.findByKeywordId("moneylion alternative"))
                .thenReturn(java.util.Optional.of(keywordMaster("moneylion alternative", "competitor", "watchlist")));

        List<RecommendationService.RecommendationResult> results = recommendationService.generateDailyRecommendations();

        assertThat(results).hasSize(1);
        assertThat(results.getFirst().actionType()).isEqualTo("watch");
        assertThat(results.getFirst().riskNote()).isEqualTo("guardrail_blocked");
        assertThat(results.getFirst().evidenceSnapshot())
                .containsEntry("keyword_status", "watchlist")
                .containsEntry("keyword_class", "competitor");
    }

    @Test
    void generateDailyRecommendationsIgnoresHistoricalSignalsFromPriorDates() {
        MarketSignalRepository marketSignalRepository = Mockito.mock(MarketSignalRepository.class);
        KeywordMasterRepository keywordMasterRepository = Mockito.mock(KeywordMasterRepository.class);
        RecommendationService recommendationService = new RecommendationService(
                marketSignalRepository,
                keywordMasterRepository,
                new ObjectMapper()
        );

        when(marketSignalRepository.findAll()).thenReturn(List.of(
                risingMarketSignalForDate(LocalDate.now(), "google", "loan app", 2),
                risingMarketSignalForDate(LocalDate.now().minusDays(1), "google", "stale keyword", 2)
        ));
        when(keywordMasterRepository.findByKeywordId("loan app"))
                .thenReturn(java.util.Optional.of(keywordMaster("loan app", "generic")));
        when(keywordMasterRepository.findByKeywordId("stale keyword"))
                .thenReturn(java.util.Optional.of(keywordMaster("stale keyword", "generic")));

        List<RecommendationService.RecommendationResult> results = recommendationService.generateDailyRecommendations();

        assertThat(results).extracting(RecommendationService.RecommendationResult::keyword)
                .containsExactly("loan app");
    }

    @Test
    void generateDailyRecommendationsPrefersDecisionSupportSignalsOverTrendOnlySignals() {
        MarketSignalRepository marketSignalRepository = Mockito.mock(MarketSignalRepository.class);
        KeywordMasterRepository keywordMasterRepository = Mockito.mock(KeywordMasterRepository.class);
        RecommendationService recommendationService = new RecommendationService(
                marketSignalRepository,
                keywordMasterRepository,
                new ObjectMapper()
        );

        when(marketSignalRepository.findAll()).thenReturn(List.of(
                marketSignal(LocalDate.now(), "google", "loan app", "keyword_trend_signal", 2),
                marketSignal(LocalDate.now(), "google", "loan app", "decision_support_signal", 2),
                marketSignal(LocalDate.now(), "google", "loan app", "auction_signal", 2),
                marketSignal(LocalDate.now(), "google", "loan app", "competitor_signal", 2)
        ));
        when(keywordMasterRepository.findByKeywordId("loan app"))
                .thenReturn(java.util.Optional.of(keywordMaster("loan app", "generic")));

        List<RecommendationService.RecommendationResult> results = recommendationService.generateDailyRecommendations();

        assertThat(results).hasSize(1);
        assertThat(results.getFirst().evidenceSnapshot()).containsEntry("signal_type", "decision_support_signal");
    }

    @Test
    void generateDailyRecommendationsBlocksKeywordsWhenChannelBudgetIsAlreadySpent() {
        MarketSignalRepository marketSignalRepository = Mockito.mock(MarketSignalRepository.class);
        KeywordMasterRepository keywordMasterRepository = Mockito.mock(KeywordMasterRepository.class);
        RecommendationService recommendationService = new RecommendationService(
                marketSignalRepository,
                keywordMasterRepository,
                new ObjectMapper()
        );

        when(marketSignalRepository.findAll()).thenReturn(List.of(
                decisionSignal(LocalDate.now(), "google", "loan app", BigDecimal.valueOf(6000), 4),
                decisionSignal(LocalDate.now(), "google", "instant loan", BigDecimal.valueOf(6000), 4)
        ));
        when(keywordMasterRepository.findByKeywordId("loan app"))
                .thenReturn(java.util.Optional.of(keywordMaster("loan app", "generic")));
        when(keywordMasterRepository.findByKeywordId("instant loan"))
                .thenReturn(java.util.Optional.of(keywordMaster("instant loan", "generic")));

        List<RecommendationService.RecommendationResult> results = recommendationService.generateDailyRecommendations();

        assertThat(results).hasSize(2);
        assertThat(results).extracting(RecommendationService.RecommendationResult::actionType)
                .containsOnly("watch");
        assertThat(results).extracting(RecommendationService.RecommendationResult::riskNote)
                .containsOnly("guardrail_blocked");
    }

    @Test
    void generateDailyRecommendationsUsesCrossChannelSignalToAvoidOverheatedChannelActions() {
        MarketSignalRepository marketSignalRepository = Mockito.mock(MarketSignalRepository.class);
        KeywordMasterRepository keywordMasterRepository = Mockito.mock(KeywordMasterRepository.class);
        RecommendationService recommendationService = new RecommendationService(
                marketSignalRepository,
                keywordMasterRepository,
                new ObjectMapper()
        );

        when(marketSignalRepository.findAll()).thenReturn(List.of(
                decisionSignal(LocalDate.now(), "google", "loan app", BigDecimal.valueOf(2500), 4),
                channelComparisonSignal(LocalDate.now(), "loan app", List.of("meta"), List.of("google"))
        ));
        when(keywordMasterRepository.findByKeywordId("loan app"))
                .thenReturn(java.util.Optional.of(keywordMaster("loan app", "generic")));

        List<RecommendationService.RecommendationResult> results = recommendationService.generateDailyRecommendations();

        assertThat(results).hasSize(1);
        assertThat(results.getFirst().actionType()).isEqualTo("watch");
        assertThat(results.getFirst().reasonCodes()).contains("channel_overheated");
        assertThat(results.getFirst().evidenceSnapshot()).containsEntry("channels_overheated", List.of("google"));
    }

    @Test
    void generateDailyRecommendationsDeduplicatesSameDaySignalsByChannelAndKeyword() {
        MarketSignalRepository marketSignalRepository = Mockito.mock(MarketSignalRepository.class);
        KeywordMasterRepository keywordMasterRepository = Mockito.mock(KeywordMasterRepository.class);
        RecommendationService recommendationService = new RecommendationService(
                marketSignalRepository,
                keywordMasterRepository,
                new ObjectMapper()
        );

        when(marketSignalRepository.findAll()).thenReturn(List.of(
                risingMarketSignalForDate(LocalDate.now(), "google", "loan app", 1),
                risingMarketSignalForDate(LocalDate.now(), "google", "loan app", 2),
                risingMarketSignalForDate(LocalDate.now(), "meta", "loan app", 2)
        ));
        when(keywordMasterRepository.findByKeywordId("loan app"))
                .thenReturn(java.util.Optional.of(keywordMaster("loan app", "generic")));

        List<RecommendationService.RecommendationResult> results = recommendationService.generateDailyRecommendations();

        assertThat(results).hasSize(2);
        assertThat(results).extracting(RecommendationService.RecommendationResult::channel)
                .containsExactlyInAnyOrder("google", "meta");
    }

    @Test
    void buildSignalsJobPersistsSignalsToMarketSignalsRepository() {
        MarketSignalRepository marketSignalRepository = Mockito.mock(MarketSignalRepository.class);
        when(marketSignalRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        AcquisitionTouchpointRepository touchpointRepository = Mockito.mock(AcquisitionTouchpointRepository.class);
        AttributionBridgeRepository attributionBridgeRepository = Mockito.mock(AttributionBridgeRepository.class);
        when(touchpointRepository.findAll()).thenReturn(List.of(
                signalTouchpoint("google", "loan app", "app-1"),
                signalTouchpoint("google", "loan app", "app-2")
        ));
        when(attributionBridgeRepository.findAll()).thenReturn(List.of(
                signalBridge("app-1", "loan-1"),
                signalBridge("app-2", "loan-2")
        ));
        BuildSignalsJob job = new BuildSignalsJob(
                marketSignalRepository,
                new SignalService(touchpointRepository, attributionBridgeRepository)
        );

        job.buildSignals();

        @SuppressWarnings("unchecked")
        var captor = org.mockito.ArgumentCaptor.forClass(List.class);
        org.mockito.Mockito.verify(marketSignalRepository).saveAll(captor.capture());

        List<MarketSignal> saved = captor.getValue();
        assertThat(saved).hasSize(5);
        assertThat(saved).extracting(MarketSignal::getSignalType)
                .containsExactlyInAnyOrder(
                        "keyword_trend_signal",
                        "auction_signal",
                        "competitor_signal",
                        "funnel_quality_signal",
                        "decision_support_signal"
                );
        assertThat(saved).extracting(MarketSignal::getChannel)
                .containsOnly("google");
        assertThat(saved).allSatisfy(signal -> {
            assertThat(signal.getMetricsJson()).isNotBlank();
            assertThat(signal.getSignalDate()).isEqualTo(LocalDate.now());
        });
    }

    private static AcquisitionTouchpoint signalTouchpoint(String channel, String keyword, String applicationId) {
        AcquisitionTouchpoint touchpoint = new AcquisitionTouchpoint();
        touchpoint.setChannel(channel);
        touchpoint.setKeywordTextSnapshot(keyword);
        touchpoint.setApplicationId(applicationId);
        touchpoint.setTouchTime(OffsetDateTime.parse("2026-04-18T08:00:00Z"));
        return touchpoint;
    }

    private static AttributionBridge signalBridge(String applicationId, String loanId) {
        AttributionBridge bridge = new AttributionBridge();
        bridge.setApplicationId(applicationId);
        bridge.setLoanId(loanId);
        bridge.setResolvedAt(OffsetDateTime.parse("2026-04-18T10:00:00Z"));
        return bridge;
    }

    private static MarketSignal risingMarketSignal(String channel, String keywordId, int fundingCount) {
        return risingMarketSignalForDate(LocalDate.of(2026, 4, 18), channel, keywordId, fundingCount);
    }

    private static MarketSignal risingMarketSignalForDate(LocalDate signalDate, String channel, String keywordId, int fundingCount) {
        return marketSignal(signalDate, channel, keywordId, "keyword_trend_signal", fundingCount);
    }

    private static MarketSignal marketSignal(
            LocalDate signalDate,
            String channel,
            String keywordId,
            String signalType,
            int fundingCount
    ) {
        MarketSignal signal = new MarketSignal();
        signal.setSignalDate(signalDate);
        signal.setChannel(channel);
        signal.setKeywordId(keywordId);
        signal.setSignalType(signalType);
        signal.setSpend(BigDecimal.valueOf(2500));
        signal.setImpressions(120);
        signal.setClicks(60);
        signal.setMetricsJson("""
                {"signal_type":"%s","trend_direction":"rising","attributed_funding_count":%d}
                """.formatted(signalType, fundingCount));
        return signal;
    }

    private static MarketSignal decisionSignal(
            LocalDate signalDate,
            String channel,
            String keywordId,
            BigDecimal spend,
            int fundingCount
    ) {
        MarketSignal signal = new MarketSignal();
        signal.setSignalDate(signalDate);
        signal.setChannel(channel);
        signal.setKeywordId(keywordId);
        signal.setSignalType("decision_support_signal");
        signal.setSpend(spend);
        signal.setImpressions(120);
        signal.setClicks(60);
        signal.setSnapshotVersion("2026-04-12_2026-04-18");
        signal.setMetricsJson("""
                {
                  "signal_type":"decision_support_signal",
                  "trend_direction":"rising",
                  "demand_trajectory":"rising",
                  "share_opportunity":"high",
                  "registration_rate":0.80,
                  "application_rate":0.60,
                  "approval_pass_rate":0.50,
                  "funding_rate":0.40,
                  "funding_count":%d
                }
                """.formatted(fundingCount));
        return signal;
    }

    private static MarketSignal channelComparisonSignal(
            LocalDate signalDate,
            String keywordId,
            List<String> channelsWithRoom,
            List<String> channelsOverheated
    ) {
        MarketSignal signal = new MarketSignal();
        signal.setSignalDate(signalDate);
        signal.setChannel("cross_channel");
        signal.setKeywordId(keywordId);
        signal.setSignalType("channel_comparison_signal");
        signal.setSpend(BigDecimal.ZERO);
        signal.setImpressions(0);
        signal.setClicks(0);
        signal.setSnapshotVersion("2026-04-12_2026-04-18");
        signal.setMetricsJson("""
                {
                  "signal_type":"channel_comparison_signal",
                  "channels_with_room":%s,
                  "channels_overheated":%s
                }
                """.formatted(toJsonArray(channelsWithRoom), toJsonArray(channelsOverheated)));
        return signal;
    }

    private static String toJsonArray(List<String> values) {
        return values.stream()
                .map(value -> "\"" + value + "\"")
                .collect(java.util.stream.Collectors.joining(",", "[", "]"));
    }

    private static KeywordMaster keywordMaster(String keywordId, String intentCategory) {
        return keywordMaster(keywordId, intentCategory, "priority");
    }

    private static KeywordMaster keywordMaster(String keywordId, String intentCategory, String status) {
        KeywordMaster keywordMaster = new KeywordMaster();
        keywordMaster.setKeywordId(keywordId);
        keywordMaster.setKeywordText(keywordId);
        keywordMaster.setChannel("google");
        keywordMaster.setIntentCategory(intentCategory);
        keywordMaster.setStatus(status);
        keywordMaster.setActive(true);
        return keywordMaster;
    }
}
