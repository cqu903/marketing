package com.company.acquisition.connectors;

import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class GooglePlayClient extends BaseHttpConnector {

    private final String rowsUrl;

    public GooglePlayClient(@Value("${acquisition.connectors.google-play.rows-url:}") String rowsUrl) {
        this.rowsUrl = rowsUrl;
    }

    public List<Map<String, String>> fetchRows() {
        return fetchRows(rowsUrl);
    }
}
