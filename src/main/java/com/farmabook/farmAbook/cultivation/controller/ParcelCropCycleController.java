package com.farmabook.farmAbook.cultivation.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.cultivation.dto.ParcelAreaAvailabilityDTO;
import com.farmabook.farmAbook.cultivation.dto.ParcelCropCycleBatchRequestDTO;
import com.farmabook.farmAbook.cultivation.dto.ParcelCropCycleRequestDTO;
import com.farmabook.farmAbook.cultivation.dto.ParcelCropCycleResponseDTO;
import com.farmabook.farmAbook.cultivation.enums.Season;
import com.farmabook.farmAbook.cultivation.service.ParcelCropCycleService;

import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/parcelCropCycle")
public class ParcelCropCycleController {

    @Autowired
    ParcelCropCycleService parcelCropCycleService;

    @PostMapping("/parcels/{parcelId}/crop-cycles")
    public ResponseEntity<ApiResponse<ParcelCropCycleResponseDTO>> addCropCycle(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID parcelId,
            @RequestBody @Valid ParcelCropCycleRequestDTO dto) {

        ParcelCropCycleResponseDTO response = parcelCropCycleService.addCropCycle(userId, parcelId, dto);
        return ApiResponseUtil.success(HttpStatus.OK, "Crop cycle saved successfully", response);
    }

    @GetMapping("/parcels/{parcelId}/crop-cycles")
    public ResponseEntity<ApiResponse<List<ParcelCropCycleResponseDTO>>> getCropCycles(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID parcelId) {

        List<ParcelCropCycleResponseDTO> cycles = parcelCropCycleService.getCropCyclesForParcel(userId, parcelId);
        return ApiResponseUtil.success(HttpStatus.OK, "Crop cycles fetched successfully", cycles);
    }

    @DeleteMapping("/crop-cycles/{cycleId}")
    public ResponseEntity<ApiResponse<Void>> deleteCropCycle(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID cycleId) {

        parcelCropCycleService.deleteCropCycle(userId, cycleId);
        return ApiResponseUtil.success(HttpStatus.OK, "Crop cycle deleted successfully", null);
    }

    @GetMapping("/cultivated-area")
    public ResponseEntity<ApiResponse<BigDecimal>> getTotalCultivatedArea(
            @AuthenticationPrincipal UUID userId,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) com.farmabook.farmAbook.cultivation.enums.Season season) {

        BigDecimal total = parcelCropCycleService.getTotalCultivatedArea(userId, year, season);
        return ApiResponseUtil.success(HttpStatus.OK, "Cultivated area calculated successfully", total);
    }

    @GetMapping("/farmer/crop-cycles")
    public ResponseEntity<ApiResponse<List<ParcelCropCycleResponseDTO>>> getCropCyclesByYear(
            @AuthenticationPrincipal UUID userId,
            @RequestParam Integer year,
            @RequestParam(required = false) Season season) {

        List<ParcelCropCycleResponseDTO> cycles = parcelCropCycleService.getCropCyclesByYear(userId, year, season);
        return ApiResponseUtil.success(HttpStatus.OK, "Crop cycles fetched successfully", cycles);
    }

    @GetMapping("/parcels/{parcelId}/available-area")
    public ResponseEntity<ApiResponse<ParcelAreaAvailabilityDTO>> getAvailableArea(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID parcelId,
            @RequestParam Integer year,
            @RequestParam Season season) {

        ParcelAreaAvailabilityDTO availability = parcelCropCycleService.getAvailableArea(userId, parcelId, year, season);
        return ApiResponseUtil.success(HttpStatus.OK, "Available area calculated successfully", availability);
    }

    @PutMapping("/parcels/{parcelId}/crop-cycles")
    public ResponseEntity<ApiResponse<List<ParcelCropCycleResponseDTO>>> setCropCyclesForSeason(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID parcelId,
            @RequestBody @Valid ParcelCropCycleBatchRequestDTO dto) {

        List<ParcelCropCycleResponseDTO> response = parcelCropCycleService.setCropCyclesForSeason(userId, parcelId, dto);
        return ApiResponseUtil.success(HttpStatus.OK, "Crop plan saved successfully", response);
    }
}
