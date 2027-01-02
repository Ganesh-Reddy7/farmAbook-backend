package com.farmabook.farmAbook.livestock.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.livestock.dto.ListingStatusDTO;
import com.farmabook.farmAbook.livestock.dto.OfferDTO;
import com.farmabook.farmAbook.livestock.dto.ReportRequestDTO;
import com.farmabook.farmAbook.livestock.dto.WantedDTO;
import com.farmabook.farmAbook.livestock.dto.WantedRequestDTO;
import com.farmabook.farmAbook.livestock.enums.ListingStatus;
import com.farmabook.farmAbook.livestock.service.RequestService;
import com.farmabook.farmAbook.livestock.service.WantedService;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** What people want to buy. */
@RestController
@RequestMapping("/api/livestock/wanted")
public class WantedController {

    private static final int WIDEST = 500;

    private final WantedService wantedService;
    private final RequestService requestService;

    public WantedController(WantedService wantedService, RequestService requestService) {
        this.wantedService = wantedService;
        this.requestService = requestService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageDTO<WantedDTO>>> search(
            @AuthenticationPrincipal UUID userId, @RequestParam String pincode,
            @RequestParam(defaultValue = "50") int radius, @RequestParam(required = false) String kind,
            @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Wanted posts fetched successfully",
                wantedService.search(userId, pincode, Math.min(radius, WIDEST), kind, page));
    }

    @GetMapping("/mine")
    public ResponseEntity<ApiResponse<PageDTO<WantedDTO>>> getMine(
            @AuthenticationPrincipal UUID userId, @RequestParam(required = false) List<ListingStatus> status,
            @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Wanted posts fetched successfully", wantedService.getMine(userId, status, page));
    }

    @GetMapping("/{wantedId}")
    public ResponseEntity<ApiResponse<WantedDTO>> getOne(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID wantedId,
            @RequestParam(required = false) String pincode) {
        return ApiResponseUtil.success("Wanted post fetched successfully", wantedService.getOne(userId, wantedId, pincode));
    }

    /** Answers with the id of the new post. */
    @PostMapping
    public ResponseEntity<ApiResponse<UUID>> create(
            @AuthenticationPrincipal UUID userId, @RequestBody @Valid WantedRequestDTO dto) {
        return ApiResponseUtil.success(HttpStatus.CREATED, "Wanted post added", wantedService.create(userId, dto));
    }

    @PutMapping("/{wantedId}")
    public ResponseEntity<ApiResponse<Void>> update(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID wantedId, @RequestBody @Valid WantedRequestDTO dto) {
        wantedService.update(userId, wantedId, dto);
        return ApiResponseUtil.success("Wanted post saved", null);
    }

    @PostMapping("/{wantedId}/status")
    public ResponseEntity<ApiResponse<Void>> setStatus(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID wantedId, @RequestBody @Valid ListingStatusDTO dto) {
        wantedService.setStatus(userId, wantedId, dto.status());
        return ApiResponseUtil.success("Wanted post saved", null);
    }

    @PostMapping("/{wantedId}/renew")
    public ResponseEntity<ApiResponse<Void>> renew(@AuthenticationPrincipal UUID userId, @PathVariable UUID wantedId) {
        wantedService.renew(userId, wantedId);
        return ApiResponseUtil.success("Wanted post renewed", null);
    }

    @PostMapping("/{wantedId}/report")
    public ResponseEntity<ApiResponse<Void>> report(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID wantedId, @RequestBody @Valid ReportRequestDTO dto) {
        wantedService.report(userId, wantedId, dto);
        return ApiResponseUtil.success("Report saved", null);
    }

    /** The user offers one of the own animals. Answers with the id of the new request. */
    @PostMapping("/{wantedId}/offers")
    public ResponseEntity<ApiResponse<UUID>> offer(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID wantedId, @RequestBody @Valid OfferDTO dto) {
        return ApiResponseUtil.success(HttpStatus.CREATED, "Offer sent", requestService.offer(userId, wantedId, dto));
    }
}
