package com.company.acquisition.connectors;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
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
        String body = readBody(url);
        if (body == null || body.isBlank()) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(body, new TypeReference<>() {});
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to read connector payload from " + url, exception);
        }
    }

    private String readBody(String url) {
        if (url.startsWith("classpath:")) {
            String resourcePath = url.substring("classpath:".length());
            try (InputStream inputStream = BaseHttpConnector.class.getClassLoader().getResourceAsStream(trimLeadingSlash(resourcePath))) {
                if (inputStream == null) {
                    throw new IllegalStateException("Classpath resource not found: " + resourcePath);
                }
                return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
            } catch (Exception exception) {
                throw new IllegalStateException("Failed to read connector payload from " + url, exception);
            }
        }
        return RestClient.create().get().uri(url).retrieve().body(String.class);
    }

    private String trimLeadingSlash(String value) {
        return value.startsWith("/") ? value.substring(1) : value;
    }
}
