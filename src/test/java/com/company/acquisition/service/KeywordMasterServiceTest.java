package com.company.acquisition.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.company.acquisition.domain.acquisition.AcquisitionTouchpoint;
import com.company.acquisition.domain.signals.KeywordMaster;
import com.company.acquisition.repository.AcquisitionTouchpointRepository;
import com.company.acquisition.repository.KeywordMasterRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

class KeywordMasterServiceTest {

    @Test
    void refreshFromTouchpointsCreatesDeduplicatedKeywordMastersWithClassification() {
        AcquisitionTouchpointRepository touchpointRepository = Mockito.mock(AcquisitionTouchpointRepository.class);
        KeywordMasterRepository keywordMasterRepository = Mockito.mock(KeywordMasterRepository.class);
        when(touchpointRepository.findAll()).thenReturn(List.of(
                touchpoint("google", " Brand-Term ", "2026-04-18T08:00:00Z"),
                touchpoint("meta", "brand term", "2026-04-18T09:00:00Z"),
                touchpoint("google", "Loan App", "2026-04-18T10:00:00Z"),
                touchpoint("google_play", "loan-app", "2026-04-18T11:00:00Z")
        ));
        when(keywordMasterRepository.findByNormalizedKeyword("brand term")).thenReturn(Optional.empty());
        when(keywordMasterRepository.findByNormalizedKeyword("loan app")).thenReturn(Optional.empty());
        when(keywordMasterRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        KeywordMasterService service = new KeywordMasterService(
                touchpointRepository,
                keywordMasterRepository,
                new ObjectMapper()
        );

        service.refreshFromTouchpoints();

        ArgumentCaptor<List<KeywordMaster>> captor = ArgumentCaptor.forClass(List.class);
        verify(keywordMasterRepository).saveAll(captor.capture());
        assertThat(captor.getValue())
                .extracting(
                        KeywordMaster::getNormalizedKeyword,
                        KeywordMaster::getIntentCategory,
                        KeywordMaster::getIntentType,
                        KeywordMaster::getTheme,
                        KeywordMaster::getKeywordCluster,
                        KeywordMaster::getChannelApplicability,
                        KeywordMaster::getStatus
                )
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple(
                                "brand term",
                                "brand",
                                "brand_defense",
                                "brand",
                                "brand-core",
                                "web",
                                "watchlist"
                        ),
                        org.assertj.core.groups.Tuple.tuple(
                                "loan app",
                                "generic",
                                "high_intent_generic",
                                "lending",
                                "generic-high-intent",
                                "web_and_app",
                                "priority"
                        )
                );
    }

    @Test
    void refreshFromTouchpointsUpdatesExistingKeywordMasterInsteadOfDuplicatingIt() {
        AcquisitionTouchpointRepository touchpointRepository = Mockito.mock(AcquisitionTouchpointRepository.class);
        KeywordMasterRepository keywordMasterRepository = Mockito.mock(KeywordMasterRepository.class);
        KeywordMaster existing = new KeywordMaster();
        existing.setKeywordId("loan app");
        existing.setKeywordText("loan app");
        existing.setNormalizedKeyword("loan app");
        existing.setRawKeywordText("loan app");
        existing.setChannel("google");
        existing.setIntentCategory("generic");
        existing.setIntentType("high_intent_generic");
        existing.setTheme("lending");
        existing.setKeywordCluster("generic-high-intent");
        existing.setChannelApplicability("web");
        existing.setStatus("active");
        existing.setActive(true);
        existing.setFirstSeenAt(OffsetDateTime.parse("2026-04-17T08:00:00Z"));
        existing.setLastSeenAt(OffsetDateTime.parse("2026-04-17T08:00:00Z"));

        when(touchpointRepository.findAll()).thenReturn(List.of(
                touchpoint("google_play", " Loan App ", "2026-04-18T12:00:00Z")
        ));
        when(keywordMasterRepository.findByNormalizedKeyword("loan app")).thenReturn(Optional.of(existing));
        when(keywordMasterRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        KeywordMasterService service = new KeywordMasterService(
                touchpointRepository,
                keywordMasterRepository,
                new ObjectMapper()
        );

        service.refreshFromTouchpoints();

        ArgumentCaptor<List<KeywordMaster>> captor = ArgumentCaptor.forClass(List.class);
        verify(keywordMasterRepository).saveAll(captor.capture());
        assertThat(captor.getValue()).hasSize(1);
        KeywordMaster saved = captor.getValue().getFirst();
        assertThat(saved).isSameAs(existing);
        assertThat(saved.getChannelApplicability()).isEqualTo("web_and_app");
        assertThat(saved.getStatus()).isEqualTo("priority");
        assertThat(saved.getLastSeenAt()).isEqualTo(OffsetDateTime.parse("2026-04-18T12:00:00Z"));
    }

    @Test
    void refreshFromTouchpointsClassifiesBrandDefenseCompetitorGenericAndExploratoryKeywords() {
        AcquisitionTouchpointRepository touchpointRepository = Mockito.mock(AcquisitionTouchpointRepository.class);
        KeywordMasterRepository keywordMasterRepository = Mockito.mock(KeywordMasterRepository.class);
        when(touchpointRepository.findAll()).thenReturn(List.of(
                touchpoint("google", "Ralph", "2026-04-18T08:00:00Z"),
                touchpoint("apple_search_ads", "Ralph App Login", "2026-04-18T08:15:00Z"),
                touchpoint("google", "MoneyLion Alternative", "2026-04-18T08:30:00Z"),
                touchpoint("meta", "Instant Cash Advance", "2026-04-18T08:45:00Z"),
                touchpoint("google", "How to improve credit before applying", "2026-04-18T09:00:00Z"),
                touchpoint("google", "Loan Customer Service Number", "2026-04-18T09:15:00Z")
        ));
        when(keywordMasterRepository.findByNormalizedKeyword("ralph")).thenReturn(Optional.empty());
        when(keywordMasterRepository.findByNormalizedKeyword("ralph app login")).thenReturn(Optional.empty());
        when(keywordMasterRepository.findByNormalizedKeyword("moneylion alternative")).thenReturn(Optional.empty());
        when(keywordMasterRepository.findByNormalizedKeyword("instant cash advance")).thenReturn(Optional.empty());
        when(keywordMasterRepository.findByNormalizedKeyword("how to improve credit before applying")).thenReturn(Optional.empty());
        when(keywordMasterRepository.findByNormalizedKeyword("loan customer service number")).thenReturn(Optional.empty());
        when(keywordMasterRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        KeywordMasterService service = new KeywordMasterService(
                touchpointRepository,
                keywordMasterRepository,
                new ObjectMapper()
        );

        service.refreshFromTouchpoints();

        ArgumentCaptor<List<KeywordMaster>> captor = ArgumentCaptor.forClass(List.class);
        verify(keywordMasterRepository).saveAll(captor.capture());
        assertThat(captor.getValue())
                .extracting(
                        KeywordMaster::getNormalizedKeyword,
                        KeywordMaster::getIntentCategory,
                        KeywordMaster::getIntentType,
                        KeywordMaster::getTheme,
                        KeywordMaster::getKeywordCluster,
                        KeywordMaster::getStatus
                )
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple(
                                "ralph",
                                "brand",
                                "brand_core",
                                "brand",
                                "brand-core",
                                "watchlist"
                        ),
                        org.assertj.core.groups.Tuple.tuple(
                                "ralph app login",
                                "defense",
                                "brand_defense",
                                "brand",
                                "brand-defense",
                                "watchlist"
                        ),
                        org.assertj.core.groups.Tuple.tuple(
                                "moneylion alternative",
                                "competitor",
                                "competitor_conquest",
                                "competition",
                                "competitor-watch",
                                "watchlist"
                        ),
                        org.assertj.core.groups.Tuple.tuple(
                                "instant cash advance",
                                "generic",
                                "high_intent_generic",
                                "lending",
                                "generic-high-intent",
                                "priority"
                        ),
                        org.assertj.core.groups.Tuple.tuple(
                                "how to improve credit before applying",
                                "exploratory",
                                "exploratory_long_tail",
                                "discovery",
                                "exploratory-long-tail",
                                "experimental"
                        ),
                        org.assertj.core.groups.Tuple.tuple(
                                "loan customer service number",
                                "negative",
                                "negative_candidate",
                                "exclusion",
                                "negative-candidate",
                                "negative_candidate"
                        )
                );
    }

    private static AcquisitionTouchpoint touchpoint(String channel, String keyword, String touchTime) {
        AcquisitionTouchpoint touchpoint = new AcquisitionTouchpoint();
        touchpoint.setChannel(channel);
        touchpoint.setKeywordId(keyword);
        touchpoint.setKeywordTextSnapshot(keyword);
        touchpoint.setTouchTime(OffsetDateTime.parse(touchTime));
        return touchpoint;
    }
}
