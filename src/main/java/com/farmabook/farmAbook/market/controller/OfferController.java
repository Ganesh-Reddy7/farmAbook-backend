package com.farmabook.farmAbook.market.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.market.dto.CounterOfferDTO;
import com.farmabook.farmAbook.market.dto.OfferDTO;
import com.farmabook.farmAbook.market.dto.OfferRequestDTO;
import com.farmabook.farmAbook.market.dto.PageDTO;
import com.farmabook.farmAbook.market.dto.SampleDTO;
import com.farmabook.farmAbook.market.enums.OfferStatus;
import com.farmabook.farmAbook.market.enums.SampleStatus;
import com.farmabook.farmAbook.market.enums.TradeSide;
import com.farmabook.farmAbook.market.service.OfferService;
import com.farmabook.farmAbook.market.service.SampleService;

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

import java.util.UUID;
import java.util.List;

@RestController
@RequestMapping("/api/market")
public class OfferController {

    private final OfferService offerService;
    private final SampleService sampleService;

    public OfferController(OfferService offerService, SampleService sampleService) {
        this.offerService = offerService;
        this.sampleService = sampleService;
    }

    @PostMapping("/listings/{listingId}/offers")
    public ResponseEntity<ApiResponse<OfferDTO>> create(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID listingId,
            @RequestBody @Valid OfferRequestDTO dto) {
        return ApiResponseUtil.success(HttpStatus.CREATED, "Offer sent", offerService.create(userId, listingId, dto));
    }

    @GetMapping("/offers")
    public ResponseEntity<ApiResponse<PageDTO<OfferDTO>>> getMine(
            @AuthenticationPrincipal UUID userId, @RequestParam TradeSide side,
            @RequestParam(required = false) List<OfferStatus> status, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Offers fetched successfully", offerService.getMine(userId, side, status, page));
    }

    /** Answers with the id of the new order. */
    @PostMapping("/offers/{offerId}/accept")
    public ResponseEntity<ApiResponse<UUID>> accept(@AuthenticationPrincipal UUID userId, @PathVariable UUID offerId) {
        return ApiResponseUtil.success("Offer accepted", offerService.accept(userId, offerId));
    }

    @PostMapping("/offers/{offerId}/reject")
    public ResponseEntity<ApiResponse<Void>> reject(@AuthenticationPrincipal UUID userId, @PathVariable UUID offerId) {
        offerService.reject(userId, offerId);
        return ApiResponseUtil.success("Offer rejected", null);
    }

    @PostMapping("/offers/{offerId}/counter")
    public ResponseEntity<ApiResponse<Void>> counter(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID offerId, @RequestBody @Valid CounterOfferDTO dto) {
        offerService.counter(userId, offerId, dto.price());
        return ApiResponseUtil.success("Offer answered", null);
    }

    @PostMapping("/offers/{offerId}/withdraw")
    public ResponseEntity<ApiResponse<Void>> withdraw(@AuthenticationPrincipal UUID userId, @PathVariable UUID offerId) {
        offerService.withdraw(userId, offerId);
        return ApiResponseUtil.success("Offer withdrawn", null);
    }

    @PostMapping("/listings/{listingId}/samples")
    public ResponseEntity<ApiResponse<Void>> requestSample(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID listingId) {
        sampleService.request(userId, listingId);
        return ApiResponseUtil.success(HttpStatus.CREATED, "Sample requested", null);
    }

    @GetMapping("/samples")
    public ResponseEntity<ApiResponse<PageDTO<SampleDTO>>> getSamples(
            @AuthenticationPrincipal UUID userId, @RequestParam TradeSide side,
            @RequestParam(required = false) List<SampleStatus> status, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Samples fetched successfully", sampleService.getMine(userId, side, status, page));
    }

    @PostMapping("/samples/{sampleId}/sent")
    public ResponseEntity<ApiResponse<Void>> sampleSent(@AuthenticationPrincipal UUID userId, @PathVariable UUID sampleId) {
        sampleService.answer(userId, sampleId, true);
        return ApiResponseUtil.success("Sample marked as sent", null);
    }

    @PostMapping("/samples/{sampleId}/decline")
    public ResponseEntity<ApiResponse<Void>> declineSample(@AuthenticationPrincipal UUID userId, @PathVariable UUID sampleId) {
        sampleService.answer(userId, sampleId, false);
        return ApiResponseUtil.success("Sample declined", null);
    }
}
