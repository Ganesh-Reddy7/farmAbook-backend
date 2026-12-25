package com.farmabook.farmAbook.mandi.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** Current daily prices of all mandis from data.gov.in (AGMARKNET). Needs a free API key. */
@Component
public class MandiFeedClient {

    public record FeedPage(List<FeedPrice> prices, int rows, long total) {
    }

    private final RestClient client;
    private final FeedParser parser;
    private final ObjectMapper json;
    private final String url;
    private final String apiKey;

    public MandiFeedClient(FeedParser parser, ObjectMapper json, @Value("${mandi.feed.url}") String url,
                           @Value("${mandi.feed.api-key:}") String apiKey) {
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(Duration.ofSeconds(20));
        requests.setReadTimeout(Duration.ofSeconds(90));
        this.client = RestClient.builder().requestFactory(requests).build();
        this.parser = parser;
        this.json = json;
        this.url = url;
        this.apiKey = apiKey.trim();
    }

    public boolean isSetUp() {
        return !apiKey.isEmpty();
    }

    public FeedPage fetch(int offset, int limit) {
        JsonNode answer;
        try {
            // Read as bytes, so that the content type the server sends does not matter
            byte[] body = client.get()
                    .uri(url + "?api-key={key}&format=json&offset={offset}&limit={limit}", apiKey, offset, limit)
                    .retrieve()
                    .body(byte[].class);
            answer = body == null ? null : json.readTree(body);
        } catch (RestClientResponseException e) {
            throw new IllegalStateException("data.gov.in answered with status " + e.getStatusCode().value());
        } catch (IOException e) {
            throw new IllegalStateException("data.gov.in did not send JSON");
        } catch (RestClientException e) {
            // The message and cause of the original can contain the address with the key
            throw new IllegalStateException("data.gov.in could not be read: " + e.getClass().getSimpleName());
        }
        if (answer == null || !answer.path("records").isArray()) {
            throw new IllegalStateException("data.gov.in sent no records");
        }
        JsonNode records = answer.get("records");
        List<FeedPrice> prices = new ArrayList<>();
        records.forEach(row -> parser.parse(row).ifPresent(prices::add));
        return new FeedPage(prices, records.size(), answer.path("total").asLong());
    }
}
