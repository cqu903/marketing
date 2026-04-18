package com.company.acquisition.connectors;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class GoogleAdsClientTest {

    @Test
    void fetchRowsSupportsClasspathFixturesForChosenV1IngestionPath() {
        GoogleAdsClient client = new GoogleAdsClient("classpath:fixtures/google-ads-rows.json");

        List<Map<String, String>> rows = client.fetchRows();

        assertThat(rows).hasSize(1);
        assertThat(rows.getFirst())
                .containsEntry("campaign_id", "fixture-campaign")
                .containsEntry("keyword_text", "loan app")
                .containsEntry("touch_time", "2026-04-18T09:30:00Z");
    }
}
