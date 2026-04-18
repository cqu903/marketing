package com.company.acquisition.connectors;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class FunnelEventsClient extends BaseHttpConnector {

    private final String rowsUrl;

    public FunnelEventsClient(@Value("${acquisition.connectors.funnel-events.rows-url:}") String rowsUrl) {
        this.rowsUrl = rowsUrl;
    }

    public List<Map<String, String>> fetchRows(OffsetDateTime windowStart, OffsetDateTime windowEnd) {
        if (rowsUrl == null || rowsUrl.isBlank()) {
            return List.of();
        }
        String uri = UriComponentsBuilder.fromUriString(rowsUrl)
                .queryParam("window_start", windowStart)
                .queryParam("window_end", windowEnd)
                .build()
                .toUriString();
        return fetchRows(uri);
    }
}
