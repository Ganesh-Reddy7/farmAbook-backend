package com.farmabook.farmAbook.market.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.market.dto.MarketProfileDTO;
import com.farmabook.farmAbook.market.dto.MarketProfileRequestDTO;
import com.farmabook.farmAbook.market.dto.MarketSummaryDTO;
import com.farmabook.farmAbook.market.dto.NotificationDTO;
import com.farmabook.farmAbook.market.dto.PageDTO;
import com.farmabook.farmAbook.market.dto.VerificationRequestDTO;
import com.farmabook.farmAbook.market.service.MarketNotificationService;
import com.farmabook.farmAbook.market.service.MarketProfileService;
import com.farmabook.farmAbook.market.service.MarketSummaryService;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/market")
public class MarketProfileController {

    private final MarketProfileService profileService;
    private final MarketNotificationService notificationService;
    private final MarketSummaryService summaryService;

    public MarketProfileController(MarketProfileService profileService, MarketNotificationService notificationService,
                                   MarketSummaryService summaryService) {
        this.profileService = profileService;
        this.notificationService = notificationService;
        this.summaryService = summaryService;
    }

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<MarketSummaryDTO>> getSummary(@AuthenticationPrincipal UUID userId) {
        return ApiResponseUtil.success("Summary fetched successfully", summaryService.getMine(userId));
    }

    @GetMapping("/profile")
    public ResponseEntity<ApiResponse<MarketProfileDTO>> getProfile(@AuthenticationPrincipal UUID userId) {
        return ApiResponseUtil.success("Market profile fetched successfully", profileService.getMine(userId));
    }

    @PutMapping("/profile")
    public ResponseEntity<ApiResponse<MarketProfileDTO>> saveProfile(
            @AuthenticationPrincipal UUID userId, @RequestBody @Valid MarketProfileRequestDTO dto) {
        return ApiResponseUtil.success("Market profile saved", profileService.saveMine(userId, dto));
    }

    @PostMapping("/profile/verification")
    public ResponseEntity<ApiResponse<Void>> submitVerification(
            @AuthenticationPrincipal UUID userId, @RequestBody @Valid VerificationRequestDTO dto) {
        profileService.submitVerification(userId, dto);
        return ApiResponseUtil.success("Document sent", null);
    }

    @GetMapping("/notifications")
    public ResponseEntity<ApiResponse<PageDTO<NotificationDTO>>> getNotifications(
            @AuthenticationPrincipal UUID userId, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Notifications fetched successfully", notificationService.getMine(userId, page));
    }

    @GetMapping("/notifications/unread-count")
    public ResponseEntity<ApiResponse<Long>> countUnread(@AuthenticationPrincipal UUID userId) {
        return ApiResponseUtil.success("Notifications counted", notificationService.countUnread(userId));
    }

    @PostMapping("/notifications/read")
    public ResponseEntity<ApiResponse<Void>> markAllRead(@AuthenticationPrincipal UUID userId) {
        notificationService.markAllRead(userId);
        return ApiResponseUtil.success("Notifications marked as read", null);
    }
}
