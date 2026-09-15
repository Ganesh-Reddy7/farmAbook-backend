package com.farmabook.farmAbook.genAI.controller;

import com.farmabook.farmAbook.genAI.service.AiClientService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.Map;

@RestController
@RequestMapping("/api/ai")
public class AiController {
    @Autowired
    private AiClientService aiService;

    @PostMapping("/chat")
    public ResponseEntity<String> chat(@RequestBody Map<String, Object> payload) {
        // Extract data sent from UI
        Long userId = Long.valueOf(payload.get("userId").toString());
        String query = payload.get("query").toString();

        // Forward to Python AI
        String aiResponse = aiService.getAiResponse(userId, query);

        return ResponseEntity.ok(aiResponse);
    }
}
