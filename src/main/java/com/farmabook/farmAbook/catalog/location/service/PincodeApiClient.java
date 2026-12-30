package com.farmabook.farmAbook.catalog.location.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.Optional;

/** The free PIN code API with the post offices of India. It only learns the PIN code, never who asks. */
@Component
public class PincodeApiClient {

    private final RestClient client;
    private final String url;

    public PincodeApiClient(@Value("${pincode.api.url:}") String url) {
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(Duration.ofSeconds(4));
        requests.setReadTimeout(Duration.ofSeconds(6));
        this.client = RestClient.builder().requestFactory(requests)
                // The API does not answer clients with the name Java sends by itself
                .defaultHeader(HttpHeaders.USER_AGENT, "pincode-lookup/1.0").build();
        this.url = url.trim();
    }

    record Place(String place, String district, String state) {
    }

    /** Empty when nobody knows this PIN code. */
    Optional<Place> find(String pincode) {
        if (url.isEmpty()) return Optional.empty();
        JsonNode answer = client.get().uri(url + "/{pincode}", pincode).retrieve().body(JsonNode.class);
        return parse(answer);
    }

    static Optional<Place> parse(JsonNode answer) {
        if (answer == null) return Optional.empty();
        JsonNode office = answer.path(0).path("PostOffice").path(0);
        String district = office.path("District").asText("");
        if (district.isEmpty()) return Optional.empty();
        String block = office.path("Block").asText("");
        String place = block.isEmpty() || block.equals("NA") || block.equals("null") ? office.path("Name").asText(district) : block;
        return Optional.of(new Place(shorten(place), shorten(district), shorten(office.path("State").asText(""))));
    }

    private static String shorten(String text) {
        return text.length() > 100 ? text.substring(0, 100) : text;
    }
}
