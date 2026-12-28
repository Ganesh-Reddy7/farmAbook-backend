package com.farmabook.farmAbook.tractor.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.tractor.dto.FuelCheckDTO;
import com.farmabook.farmAbook.tractor.dto.FuelPurchaseDTO;
import com.farmabook.farmAbook.tractor.dto.FuelReportDTO;
import com.farmabook.farmAbook.tractor.service.TractorFuelService;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/tractor-fuel")
public class TractorFuelController {

    private final TractorFuelService fuelService;

    public TractorFuelController(TractorFuelService fuelService) {
        this.fuelService = fuelService;
    }

    /** Diesel of one tractor or of all, in this financial year or the one starting in {@code year}. */
    @GetMapping
    public ResponseEntity<ApiResponse<FuelReportDTO>> getReport(
            @AuthenticationPrincipal UUID userId, @RequestParam(required = false) Long tractorId,
            @RequestParam(required = false) Integer year) {
        return ApiResponseUtil.success("Diesel fetched successfully", fuelService.getReport(userId, tractorId, year));
    }

    /** Corrects the estimated diesel in a tank: what is left, or what was used or lost beyond the estimate. */
    @PostMapping("/checks")
    public ResponseEntity<ApiResponse<Void>> addCheck(
            @AuthenticationPrincipal UUID userId, @RequestBody @Valid FuelCheckDTO dto) {
        fuelService.addCheck(userId, dto);
        return ApiResponseUtil.success(HttpStatus.CREATED, "Diesel changed", null);
    }

    @DeleteMapping("/checks/{checkId}")
    public ResponseEntity<ApiResponse<Void>> removeCheck(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID checkId) {
        fuelService.removeCheck(userId, checkId);
        return ApiResponseUtil.success("Entry removed", null);
    }

    /** Corrects the litres and money of a diesel expense. */
    @PutMapping("/purchases/{expenseId}")
    public ResponseEntity<ApiResponse<Void>> correctPurchase(
            @AuthenticationPrincipal UUID userId, @PathVariable Long expenseId, @RequestBody @Valid FuelPurchaseDTO dto) {
        fuelService.correctPurchase(userId, expenseId, dto);
        return ApiResponseUtil.success("Diesel changed", null);
    }
}
