package com.farmabook.farmAbook.ai.controller;

import com.farmabook.farmAbook.ai.service.AiClientService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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

    /** For admins only, because the userId of the request is not checked. */
    @PostMapping("/chat")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> chat(@RequestBody Map<String, Object> payload) {
        // Extract data sent from UI
        Long userId = Long.valueOf(payload.get("userId").toString());
        String query = payload.get("query").toString();

        // Forward to Python AI
        String aiResponse = aiService.getAiResponse(userId, query);

        return ResponseEntity.ok(aiResponse);
    }
}
