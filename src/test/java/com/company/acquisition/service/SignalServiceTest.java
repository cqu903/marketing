package com.company.acquisition.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class SignalServiceTest {

    @Test
    void computeKeywordTrendSignalMarksRisingKeyword() {
        var signal = SignalService.computeKeywordTrendSignal("loan app", List.of(100, 120, 170));

        assertThat(signal.get("signal_type")).isEqualTo("keyword_trend_signal");
        assertThat(signal.get("signal_key")).isEqualTo("loan app");
        assertThat(signal.get("trend_direction")).isEqualTo("rising");
        assertThat(signal.get("history")).isEqualTo(List.of(100, 120, 170));
    }

    @Test
    void computeCompetitorSignalUsesNormalizedKeywords() {
        var signal = SignalService.computeCompetitorSignal(
                "competitor_x",
                List.of(" instant  loan ", "LOAN app")
        );

        assertThat(signal.get("signal_type")).isEqualTo("competitor_signal");
        assertThat(signal.get("competitor")).isEqualTo("competitor_x");
        assertThat(signal.get("keyword_count")).isEqualTo(2);
        assertThat(signal.get("keywords")).isEqualTo(List.of("instant loan", "loan app"));
    }

    @Test
    void computeKeywordTrendSignalHandlesEmptyHistoryAsFlat() {
        var signal = SignalService.computeKeywordTrendSignal("Loan App", List.of());

        assertThat(signal.get("signal_type")).isEqualTo("keyword_trend_signal");
        assertThat(signal.get("signal_key")).isEqualTo("loan app");
        assertThat(signal.get("trend_direction")).isEqualTo("flat");
        assertThat(signal.get("history")).isEqualTo(List.of());
    }

    @Test
    void normalizeKeywordHandlesNullInput() {
        assertThat(SignalService.normalizeKeyword(null)).isEqualTo("");
    }

    @Test
    void normalizeKeywordStripsPunctuationAndNormalizesWhitespace() {
        assertThat(SignalService.normalizeKeyword("  LOAN-App / Instant??  "))
                .isEqualTo("loan app instant");
    }

    @Test
    void computeCompetitorSignalHandlesNullKeywords() {
        var signal = SignalService.computeCompetitorSignal(
                "competitor_x",
                Arrays.asList(null, "  APP Loan ", " ", null, " instant loan ")
        );

        assertThat(signal.get("signal_type")).isEqualTo("competitor_signal");
        assertThat(signal.get("keyword_count")).isEqualTo(2);
        assertThat(signal.get("keywords")).isEqualTo(List.of("app loan", "instant loan"));
    }
}
