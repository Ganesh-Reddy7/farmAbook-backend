package com.farmabook.farmAbook.market.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.market.dto.AvailabilityDTO;
import com.farmabook.farmAbook.market.dto.ImageDTO;
import com.farmabook.farmAbook.market.dto.ListingDTO;
import com.farmabook.farmAbook.market.dto.ListingDetailDTO;
import com.farmabook.farmAbook.market.dto.ListingFileDTO;
import com.farmabook.farmAbook.market.dto.ListingFileRequestDTO;
import com.farmabook.farmAbook.market.dto.ListingRequestDTO;
import com.farmabook.farmAbook.market.dto.ListingStatusRequestDTO;
import com.farmabook.farmAbook.market.dto.PageDTO;
import com.farmabook.farmAbook.market.dto.PriceSuggestionDTO;
import com.farmabook.farmAbook.market.enums.ListingSort;
import com.farmabook.farmAbook.market.enums.ListingStatus;
import com.farmabook.farmAbook.market.enums.QualityGrade;
import com.farmabook.farmAbook.market.service.ListingService;
import com.farmabook.farmAbook.market.service.PriceSuggestionService;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/market")
public class ListingController {

    private final ListingService listingService;
    private final PriceSuggestionService priceSuggestionService;

    public ListingController(ListingService listingService, PriceSuggestionService priceSuggestionService) {
        this.listingService = listingService;
        this.priceSuggestionService = priceSuggestionService;
    }

    @GetMapping("/availability")
    public ResponseEntity<ApiResponse<List<AvailabilityDTO>>> getAvailability(
            @AuthenticationPrincipal UUID userId,
            @RequestParam(required = false) UUID stateId, @RequestParam(required = false) UUID districtId) {
        return ApiResponseUtil.success("Availability fetched successfully",
                listingService.getAvailability(userId, stateId, districtId));
    }

    @GetMapping("/price-suggestion")
    public ResponseEntity<ApiResponse<PriceSuggestionDTO>> suggestPrice(
            @RequestParam UUID cropId, @RequestParam(required = false) UUID stateId) {
        return ApiResponseUtil.success("Price suggested", priceSuggestionService.suggest(cropId, stateId));
    }

    @GetMapping("/listings")
    public ResponseEntity<ApiResponse<PageDTO<ListingDTO>>> search(
            @AuthenticationPrincipal UUID userId,
            @RequestParam(required = false) UUID cropId,
            @RequestParam(required = false) UUID stateId,
            @RequestParam(required = false) UUID districtId,
            @RequestParam(required = false) QualityGrade minGrade,
            @RequestParam(defaultValue = "false") boolean organic,
            @RequestParam(defaultValue = "false") boolean inspected,
            @RequestParam(defaultValue = "NEWEST") ListingSort sort,
            @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Listings fetched successfully", listingService.search(
                userId, cropId, stateId, districtId, minGrade, organic, inspected, sort, page));
    }

    @GetMapping("/listings/mine")
    public ResponseEntity<ApiResponse<PageDTO<ListingDTO>>> getMine(
            @AuthenticationPrincipal UUID userId, @RequestParam(required = false) List<ListingStatus> status,
            @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Listings fetched successfully", listingService.getMine(userId, status, page));
    }

    @GetMapping("/listings/{listingId}")
    public ResponseEntity<ApiResponse<ListingDetailDTO>> getDetail(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID listingId) {
        return ApiResponseUtil.success("Listing fetched successfully", listingService.getDetail(userId, listingId));
    }

    @PostMapping("/listings")
    public ResponseEntity<ApiResponse<ListingDTO>> create(
            @AuthenticationPrincipal UUID userId, @RequestBody @Valid ListingRequestDTO dto) {
        return ApiResponseUtil.success(HttpStatus.CREATED, "Listing added", listingService.create(userId, dto));
    }

    @PutMapping("/listings/{listingId}")
    public ResponseEntity<ApiResponse<ListingDTO>> update(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID listingId,
            @RequestBody @Valid ListingRequestDTO dto) {
        return ApiResponseUtil.success("Listing saved", listingService.update(userId, listingId, dto));
    }

    @PatchMapping("/listings/{listingId}/status")
    public ResponseEntity<ApiResponse<Void>> setStatus(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID listingId,
            @RequestBody @Valid ListingStatusRequestDTO dto) {
        listingService.setStatus(userId, listingId, dto.status());
        return ApiResponseUtil.success("Listing saved", null);
    }

    @PostMapping("/listings/{listingId}/inspection")
    public ResponseEntity<ApiResponse<Void>> requestInspection(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID listingId) {
        listingService.requestInspection(userId, listingId);
        return ApiResponseUtil.success("Inspection requested", null);
    }

    @PostMapping("/listings/{listingId}/files")
    public ResponseEntity<ApiResponse<ListingFileDTO>> addFile(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID listingId,
            @RequestBody @Valid ListingFileRequestDTO dto) {
        return ApiResponseUtil.success(HttpStatus.CREATED, "File added", listingService.addFile(userId, listingId, dto));
    }

    @DeleteMapping("/listings/{listingId}/files/{fileId}")
    public ResponseEntity<ApiResponse<Void>> deleteFile(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID listingId, @PathVariable UUID fileId) {
        listingService.deleteFile(userId, listingId, fileId);
        return ApiResponseUtil.success("File deleted", null);
    }

    @GetMapping("/files/{fileId}")
    public ResponseEntity<ApiResponse<ImageDTO>> getFile(@PathVariable UUID fileId) {
        return ApiResponseUtil.success("File fetched successfully", listingService.getFile(fileId));
    }
}
