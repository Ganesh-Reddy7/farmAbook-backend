package com.farmabook.farmAbook.ai.controller;

import com.farmabook.farmAbook.ai.dto.AnswerDTO;
import com.farmabook.farmAbook.ai.dto.AssistantStatusDTO;
import com.farmabook.farmAbook.ai.dto.QuestionDTO;
import com.farmabook.farmAbook.ai.service.AssistantService;
import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final AssistantService assistantService;

    public AiController(AssistantService assistantService) {
        this.assistantService = assistantService;
    }

    /** The app asks when the chat opens, which also wakes up the AI. */
    @GetMapping("/status")
    public ResponseEntity<ApiResponse<AssistantStatusDTO>> getStatus() {
        return ApiResponseUtil.success("Status fetched successfully", assistantService.getStatus());
    }

    @PostMapping("/chat")
    public ResponseEntity<ApiResponse<AnswerDTO>> ask(
            @AuthenticationPrincipal UUID userId, @RequestBody @Valid QuestionDTO dto) {
        return ApiResponseUtil.success("Question answered successfully", assistantService.answer(userId, dto));
    }
}
