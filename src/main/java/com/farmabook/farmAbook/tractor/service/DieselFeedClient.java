package com.farmabook.farmAbook.tractor.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Diesel prices of the day for all districts of India, as one public file. It is always read as a whole, so nobody
 * learns where our farmers are.
 */
@Component
public class DieselFeedClient {

    /** @param district the same as the state for the price of the whole state */
    public record FeedPrice(String state, String district, BigDecimal price) {
    }

    public record Feed(LocalDate date, List<FeedPrice> prices) {
    }

    private static final BigDecimal LOWEST = BigDecimal.valueOf(50);
    private static final BigDecimal HIGHEST = BigDecimal.valueOf(200);

    private final RestClient client;
    private final ObjectMapper json;
    private final String url;

    public DieselFeedClient(ObjectMapper json, @Value("${diesel.feed.url:}") String url) {
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(Duration.ofSeconds(20));
        requests.setReadTimeout(Duration.ofSeconds(30));
        this.client = RestClient.builder().requestFactory(requests).build();
        this.json = json;
        this.url = url.trim();
    }

    public boolean isSetUp() {
        return !url.isEmpty();
    }

    public Feed fetch() {
        try {
            byte[] body = client.get().uri(url).retrieve().body(byte[].class);
            return parse(json.readTree(body == null ? new byte[0] : body));
        } catch (IOException e) {
            throw new IllegalStateException("The diesel prices are not JSON");
        }
    }

    static Feed parse(JsonNode answer) {
        List<FeedPrice> prices = new ArrayList<>();
        for (JsonNode row : answer.path("diesel")) {
            // Some names are in two states, and the feed does not say which one it means
            if (!row.path("state").isTextual() || !row.path("city").isTextual() || !row.path("price").isNumber()) continue;
            BigDecimal price = row.path("price").decimalValue();
            if (price.compareTo(LOWEST) < 0 || price.compareTo(HIGHEST) > 0) continue;
            prices.add(new FeedPrice(row.path("state").asText(), row.path("city").asText(), price));
        }
        if (prices.isEmpty()) throw new IllegalStateException("The feed has no diesel prices");
        return new Feed(OffsetDateTime.parse(answer.path("last_updated_ist").asText()).toLocalDate(), prices);
    }
}
