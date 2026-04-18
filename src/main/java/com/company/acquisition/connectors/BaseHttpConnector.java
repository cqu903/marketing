package com.company.acquisition.connectors;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.springframework.web.client.RestClient;

abstract class BaseHttpConnector {

    private final ObjectMapper objectMapper = new ObjectMapper();

    protected List<Map<String, String>> fetchRows(String url) {
        if (url == null || url.isBlank()) {
            return Collections.emptyList();
        }
        String body = RestClient.create().get().uri(url).retrieve().body(String.class);
        if (body == null || body.isBlank()) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(body, new TypeReference<>() {});
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to read connector payload from " + url, exception);
        }
    }
}
