package com.farmabook.farmAbook.exchange.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.exchange.dto.DealDTO;
import com.farmabook.farmAbook.exchange.dto.DealDetailDTO;
import com.farmabook.farmAbook.exchange.dto.DealNoteDTO;
import com.farmabook.farmAbook.exchange.dto.DealRatingDTO;
import com.farmabook.farmAbook.exchange.dto.DealRequestDTO;
import com.farmabook.farmAbook.exchange.dto.DealResultDTO;
import com.farmabook.farmAbook.exchange.enums.DealSide;
import com.farmabook.farmAbook.exchange.enums.DealStatus;
import com.farmabook.farmAbook.exchange.service.DealQueryService;
import com.farmabook.farmAbook.exchange.service.DealService;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Renting and buying, for both sides. */
@RestController
@RequestMapping("/api/exchange")
public class DealController {

    private final DealService dealService;
    private final DealQueryService queryService;

    public DealController(DealService dealService, DealQueryService queryService) {
        this.dealService = dealService;
        this.queryService = queryService;
    }

    /** Asks the owner. Answers with the id of the new deal. */
    @PostMapping("/items/{itemId}/deals")
    public ResponseEntity<ApiResponse<UUID>> request(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID itemId, @RequestBody @Valid DealRequestDTO dto) {
        return ApiResponseUtil.success(HttpStatus.CREATED, "Request sent", dealService.request(userId, itemId, dto));
    }

    @GetMapping("/deals")
    public ResponseEntity<ApiResponse<PageDTO<DealDTO>>> getMine(
            @AuthenticationPrincipal UUID userId, @RequestParam DealSide side,
            @RequestParam(required = false) List<DealStatus> status, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Deals fetched successfully", queryService.getMine(userId, side, status, page));
    }

    @GetMapping("/deals/{dealId}")
    public ResponseEntity<ApiResponse<DealDetailDTO>> getOne(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID dealId) {
        return ApiResponseUtil.success("Deal fetched successfully", queryService.getDetail(userId, dealId));
    }

    @PostMapping("/deals/{dealId}/accept")
    public ResponseEntity<ApiResponse<Void>> accept(@AuthenticationPrincipal UUID userId, @PathVariable UUID dealId) {
        dealService.accept(userId, dealId);
        return ApiResponseUtil.success("Request accepted", null);
    }

    @PostMapping("/deals/{dealId}/decline")
    public ResponseEntity<ApiResponse<Void>> decline(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID dealId, @RequestBody @Valid DealNoteDTO dto) {
        dealService.decline(userId, dealId, dto);
        return ApiResponseUtil.success("Request declined", null);
    }

    @PostMapping("/deals/{dealId}/cancel")
    public ResponseEntity<ApiResponse<Void>> cancel(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID dealId, @RequestBody @Valid DealNoteDTO dto) {
        dealService.cancel(userId, dealId, dto);
        return ApiResponseUtil.success("Deal cancelled", null);
    }

    @PostMapping("/deals/{dealId}/hand-over")
    public ResponseEntity<ApiResponse<Void>> handOver(@AuthenticationPrincipal UUID userId, @PathVariable UUID dealId) {
        dealService.handOver(userId, dealId);
        return ApiResponseUtil.success("Item handed over", null);
    }

    /** A rented item came back, or an item was sold. */
    @PostMapping("/deals/{dealId}/complete")
    public ResponseEntity<ApiResponse<Void>> complete(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID dealId, @RequestBody @Valid DealResultDTO dto) {
        dealService.complete(userId, dealId, dto);
        return ApiResponseUtil.success("Deal completed", null);
    }

    @PostMapping("/deals/{dealId}/paid")
    public ResponseEntity<ApiResponse<Void>> markPaid(@AuthenticationPrincipal UUID userId, @PathVariable UUID dealId) {
        dealService.markPaid(userId, dealId);
        return ApiResponseUtil.success("Payment saved", null);
    }

    @PostMapping("/deals/{dealId}/rating")
    public ResponseEntity<ApiResponse<Void>> rate(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID dealId, @RequestBody @Valid DealRatingDTO dto) {
        dealService.rate(userId, dealId, dto);
        return ApiResponseUtil.success("Rating saved", null);
    }
}
