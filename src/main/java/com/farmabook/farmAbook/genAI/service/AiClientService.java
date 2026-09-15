package com.farmabook.farmAbook.genAI.service;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

@Service
public class AiClientService {
    private final RestTemplate restTemplate = new RestTemplate();
    private final String PYTHON_URL = "http://localhost:8000/ask";

    public String getAiResponse(Long userId, String userQuery) {
        // Create the payload to send to Python
        Map<String, Object> payload = new HashMap<>();
        payload.put("user_id", userId);
        payload.put("query", userQuery);

        // Send POST request
        ResponseEntity<Map> response = restTemplate.postForEntity(PYTHON_URL, payload, Map.class);
        return (String) response.getBody().get("answer");
    }
}
