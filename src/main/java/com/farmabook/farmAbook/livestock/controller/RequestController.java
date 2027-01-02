package com.farmabook.farmAbook.livestock.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.livestock.dto.LivestockNoticeDTO;
import com.farmabook.farmAbook.livestock.dto.LivestockSummaryDTO;
import com.farmabook.farmAbook.livestock.dto.NewLivestockNoticesDTO;
import com.farmabook.farmAbook.livestock.dto.NoteDTO;
import com.farmabook.farmAbook.livestock.dto.RatingRequestDTO;
import com.farmabook.farmAbook.livestock.dto.RequestDTO;
import com.farmabook.farmAbook.livestock.dto.RequestDetailDTO;
import com.farmabook.farmAbook.livestock.dto.SoldDTO;
import com.farmabook.farmAbook.livestock.enums.RequestSide;
import com.farmabook.farmAbook.livestock.enums.RequestStatus;
import com.farmabook.farmAbook.livestock.service.LivestockNotices;
import com.farmabook.farmAbook.livestock.service.RatingService;
import com.farmabook.farmAbook.livestock.service.RequestQueryService;
import com.farmabook.farmAbook.livestock.service.RequestService;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Requests between buyers and sellers, for both sides, and what is new. */
@RestController
@RequestMapping("/api/livestock")
public class RequestController {

    private final RequestService requestService;
    private final RequestQueryService queryService;
    private final RatingService ratingService;
    private final LivestockNotices notices;

    public RequestController(RequestService requestService, RequestQueryService queryService, RatingService ratingService,
                             LivestockNotices notices) {
        this.requestService = requestService;
        this.ratingService = ratingService;
        this.queryService = queryService;
        this.notices = notices;
    }

    @GetMapping("/requests")
    public ResponseEntity<ApiResponse<PageDTO<RequestDTO>>> getMine(
            @AuthenticationPrincipal UUID userId, @RequestParam RequestSide side,
            @RequestParam(required = false) List<RequestStatus> status, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Requests fetched successfully", queryService.getMine(userId, side, status, page));
    }

    @GetMapping("/requests/{requestId}")
    public ResponseEntity<ApiResponse<RequestDetailDTO>> getOne(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID requestId) {
        return ApiResponseUtil.success("Request fetched successfully", queryService.getDetail(userId, requestId));
    }

    @PostMapping("/requests/{requestId}/accept")
    public ResponseEntity<ApiResponse<Void>> accept(@AuthenticationPrincipal UUID userId, @PathVariable UUID requestId) {
        requestService.accept(userId, requestId);
        return ApiResponseUtil.success("Request accepted", null);
    }

    @PostMapping("/requests/{requestId}/decline")
    public ResponseEntity<ApiResponse<Void>> decline(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID requestId, @RequestBody @Valid NoteDTO dto) {
        requestService.decline(userId, requestId, dto);
        return ApiResponseUtil.success("Request declined", null);
    }

    @PostMapping("/requests/{requestId}/cancel")
    public ResponseEntity<ApiResponse<Void>> cancel(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID requestId, @RequestBody @Valid NoteDTO dto) {
        requestService.cancel(userId, requestId, dto);
        return ApiResponseUtil.success("Request cancelled", null);
    }

    @PostMapping("/requests/{requestId}/sold")
    public ResponseEntity<ApiResponse<Void>> sold(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID requestId, @RequestBody @Valid SoldDTO dto) {
        requestService.sold(userId, requestId, dto);
        return ApiResponseUtil.success("Marked as sold", null);
    }

    /** Once by each side, after it was sold. */
    @PostMapping("/requests/{requestId}/rating")
    public ResponseEntity<ApiResponse<Void>> rate(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID requestId, @RequestBody @Valid RatingRequestDTO dto) {
        ratingService.rate(userId, requestId, dto);
        return ApiResponseUtil.success("Rating saved", null);
    }

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<LivestockSummaryDTO>> getSummary(
            @AuthenticationPrincipal UUID userId, Authentication authentication) {
        boolean admin = authentication.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        return ApiResponseUtil.success("Summary fetched successfully", queryService.getSummary(userId, admin));
    }

    @GetMapping("/notices")
    public ResponseEntity<ApiResponse<PageDTO<LivestockNoticeDTO>>> getNotices(
            @AuthenticationPrincipal UUID userId, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Notices fetched successfully", notices.getMine(userId, page));
    }

    @GetMapping("/notices/new")
    public ResponseEntity<ApiResponse<NewLivestockNoticesDTO>> getNewNotices(
            @AuthenticationPrincipal UUID userId, @RequestParam(required = false) LocalDateTime since) {
        return ApiResponseUtil.success("Notices fetched successfully", notices.getNew(userId, since));
    }

    @PostMapping("/notices/read")
    public ResponseEntity<ApiResponse<Void>> markNoticesRead(@AuthenticationPrincipal UUID userId) {
        notices.markAllRead(userId);
        return ApiResponseUtil.success("Notices marked as read", null);
    }
}
