package com.company.acquisition.connectors;

import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class GoogleAdsClient extends BaseHttpConnector {

    private final String rowsUrl;

    public GoogleAdsClient(@Value("${acquisition.connectors.google-ads.rows-url:}") String rowsUrl) {
        this.rowsUrl = rowsUrl;
    }

    public List<Map<String, String>> fetchRows() {
        return fetchRows(rowsUrl);
    }
}
