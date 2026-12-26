package com.farmabook.farmAbook.ai.service;

import com.farmabook.farmAbook.ai.enums.Topic;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

/** Asks a model that runs in Ollama on our own computer. Free, and nothing leaves it. */
@Component
public class OllamaTopicFinder implements TopicFinder {

    private static final Logger log = LoggerFactory.getLogger(OllamaTopicFinder.class);

    private final RestClient client;
    private final ObjectMapper json;
    private final String model;
    private final String instructions;
    private final AtomicBoolean preparing = new AtomicBoolean();

    public OllamaTopicFinder(ObjectMapper json, @Value("${ai.ollama.url}") String url,
                             @Value("${ai.ollama.model}") String model,
                             @Value("classpath:ai/topics.txt") Resource instructions) throws IOException {
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(Duration.ofSeconds(3));
        // Loading the model and reading the instructions takes about a minute on a small computer
        requests.setReadTimeout(Duration.ofSeconds(100));
        this.client = RestClient.builder().baseUrl(url).requestFactory(requests).build();
        this.json = json;
        this.model = model;
        this.instructions = instructions.getContentAsString(StandardCharsets.UTF_8);
    }

    @Override
    public Topic find(String question) {
        try {
            JsonNode answer = client.post().uri("/api/chat").contentType(MediaType.APPLICATION_JSON)
                    .body(request(question)).retrieve().body(JsonNode.class);
            // The format allows nothing but a topic in quotes
            return Topic.valueOf(json.readTree(answer.path("message").path("content").asText()).asText());
        } catch (RestClientException | IOException | IllegalArgumentException | NullPointerException e) {
            // Never the question: it is private
            log.warn("The AI gave no topic: {}", e.getClass().getSimpleName());
            throw new AssistantUnavailableException();
        }
    }

    private Map<String, Object> request(String question) {
        return Map.of("model", model, "stream", false, "keep_alive", "30m",
                "format", Map.of("type", "string", "enum", Arrays.stream(Topic.values()).map(Enum::name).toList()),
                "options", Map.of("temperature", 0, "num_predict", 12),
                "messages", List.of(Map.of("role", "system", "content", instructions),
                        Map.of("role", "user", "content", question)));
    }

    @Override
    public boolean prepare() {
        if (!hasModel()) return false;
        if (preparing.compareAndSet(false, true)) {
            CompletableFuture.runAsync(() -> find("hello")).whenComplete((topic, e) -> preparing.set(false));
        }
        return true;
    }

    private boolean hasModel() {
        try {
            JsonNode models = client.get().uri("/api/tags").retrieve().body(JsonNode.class);
            for (JsonNode m : models.path("models")) {
                String name = m.path("name").asText();
                if (name.equals(model) || name.equals(model + ":latest")) return true;
            }
            log.warn("Ollama does not have the model {}", model);
        } catch (RestClientException | NullPointerException e) {
            log.warn("Ollama does not answer: {}", e.getClass().getSimpleName());
        }
        return false;
    }
}
