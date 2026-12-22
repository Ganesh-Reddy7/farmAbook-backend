package com.farmabook.farmAbook.cultivation.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.cultivation.dto.CropReturnCreateRequestDTO;
import com.farmabook.farmAbook.cultivation.dto.CropReturnDTO;
import com.farmabook.farmAbook.cultivation.service.CropReturnService;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/crop-returns")
public class CropReturnController {

    private final CropReturnService cropReturnService;

    public CropReturnController(CropReturnService cropReturnService) {
        this.cropReturnService = cropReturnService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CropReturnDTO>> createReturn(
            @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody CropReturnCreateRequestDTO dto) {
        return ApiResponseUtil.success(HttpStatus.CREATED, "Return saved successfully",
                cropReturnService.createReturn(userId, dto));
    }

    @GetMapping("/crop-cycle/{cycleId}")
    public ResponseEntity<ApiResponse<List<CropReturnDTO>>> getReturnsByCycle(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID cycleId) {
        return ApiResponseUtil.success("Returns fetched successfully",
                cropReturnService.getReturnsByCycle(userId, cycleId));
    }

    @GetMapping("/financial-year/{year}")
    public ResponseEntity<ApiResponse<List<CropReturnDTO>>> getReturnsByFinancialYear(
            @AuthenticationPrincipal UUID userId,
            @PathVariable int year) {
        return ApiResponseUtil.success("Returns fetched successfully",
                cropReturnService.getReturnsByFinancialYear(userId, year));
    }

    @DeleteMapping("/{returnId}")
    public ResponseEntity<ApiResponse<Void>> deleteReturn(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID returnId) {
        cropReturnService.deleteReturn(userId, returnId);
        return ApiResponseUtil.success("Return deleted successfully", null);
    }
}
