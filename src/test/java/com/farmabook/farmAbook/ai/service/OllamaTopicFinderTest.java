package com.farmabook.farmAbook.ai.service;

import com.farmabook.farmAbook.ai.enums.Topic;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OllamaTopicFinderTest {

    private final ObjectMapper json = new ObjectMapper();
    private final AtomicReference<String> asked = new AtomicReference<>();
    private HttpServer server;
    private String reply = "\\\"PROFIT\\\"";

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/chat", call -> {
            asked.set(new String(call.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            send(call, "{\"message\":{\"content\":\"" + reply + "\"}}");
        });
        server.createContext("/api/tags", call -> send(call, "{\"models\":[{\"name\":\"small:latest\"}]}"));
        server.start();
    }

    private void send(com.sun.net.httpserver.HttpExchange call, String body) throws java.io.IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        call.getResponseHeaders().add("Content-Type", "application/json");
        call.sendResponseHeaders(200, bytes.length);
        call.getResponseBody().write(bytes);
        call.close();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private OllamaTopicFinder finder(String model) throws Exception {
        return new OllamaTopicFinder(json, "http://127.0.0.1:" + server.getAddress().getPort(), model,
                new ClassPathResource("ai/topics.txt"));
    }

    @Test
    void sendsOnlyTheInstructionsAndTheQuestion() throws Exception {
        assertThat(finder("small").find("ఎంత లాభం?")).isEqualTo(Topic.PROFIT);

        JsonNode request = json.readTree(asked.get());
        assertThat(request.at("/messages")).hasSize(2);
        assertThat(request.at("/messages/0/content").asText())
                .isEqualTo(new ClassPathResource("ai/topics.txt").getContentAsString(StandardCharsets.UTF_8));
        assertThat(request.at("/messages/1/content").asText()).isEqualTo("ఎంత లాభం?");
        assertThat(request.at("/format/enum")).hasSize(Topic.forAi().size());
    }

    @Test
    void theInstructionsDescribeEveryTopic() throws Exception {
        String text = new ClassPathResource("ai/topics.txt").getContentAsString(StandardCharsets.UTF_8);
        assertThat(text).doesNotContain(Topic.PERSON.name());
        for (Topic topic : Topic.forAi()) {
            assertThat(text).contains("\n" + topic + ": ").contains("-> " + topic + "\n");
        }
    }

    @Test
    void anotherReplyOrNoServerMeansUnavailable() throws Exception {
        reply = "I think profit";
        assertThatThrownBy(() -> finder("small").find("x")).isInstanceOf(AssistantUnavailableException.class);
        OllamaTopicFinder finder = finder("small");
        server.stop(0);
        assertThatThrownBy(() -> finder.find("x")).isInstanceOf(AssistantUnavailableException.class);
        assertThat(finder.prepare()).isFalse();
    }

    @Test
    void isReadyOnlyWithTheModel() throws Exception {
        assertThat(finder("small").prepare()).isTrue();
        assertThat(finder("large").prepare()).isFalse();
    }
}
