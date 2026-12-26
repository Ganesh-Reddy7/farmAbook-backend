package com.farmabook.farmAbook.legacy.controller;

import com.farmabook.farmAbook.legacy.dto.CropDTO;
import com.farmabook.farmAbook.legacy.dto.CropPerformanceReportDTO;
import com.farmabook.farmAbook.legacy.dto.CropReturnsDTO;
import com.farmabook.farmAbook.legacy.service.CropService;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/crops")
public class CropController {

    private final CropService cropService;

    public CropController(CropService cropService) {
        this.cropService = cropService;
    }

    @PostMapping
    public ResponseEntity<CropDTO> addCrop(@AuthenticationPrincipal UUID userId, @Valid @RequestBody CropDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(cropService.addCrop(userId, dto));
    }

    @GetMapping("/farmer/{farmerId}")
    public ResponseEntity<List<CropDTO>> getCropsByFarmer(@AuthenticationPrincipal UUID userId, @PathVariable Long farmerId) {
        return ResponseEntity.ok(cropService.getCropsByFarmer(userId, farmerId));
    }

    @GetMapping("/farmer/{farmerId}/range")
    public ResponseEntity<List<CropDTO>> getCropsByDateRange(
            @AuthenticationPrincipal UUID userId, @PathVariable Long farmerId,
            @RequestParam String startDate,
            @RequestParam String endDate) {

        LocalDate start = LocalDate.parse(startDate);
        LocalDate end = LocalDate.parse(endDate);

        return ResponseEntity.ok(cropService.getCropsByFarmerAndDateRange(userId, farmerId, start, end));
    }

    @GetMapping("/farmer/{farmerId}/financial-year/{year}")
    public ResponseEntity<List<CropDTO>> getCropsByFinancialYear(
            @AuthenticationPrincipal UUID userId, @PathVariable Long farmerId,
            @PathVariable int year) {

        return ResponseEntity.ok(cropService.getCropsByFinancialYear(userId, farmerId, year));
    }

    @GetMapping("/farmer/{farmerId}/dropdown/fy/{year}")
    public ResponseEntity<List<CropDTO>> getCropsDropdownByFY(
            @AuthenticationPrincipal UUID userId, @PathVariable Long farmerId,
            @PathVariable int year) {

        List<CropDTO> crops = cropService.getCropsDropdownByFinancialYear(userId, farmerId, year);
        return ResponseEntity.ok(crops);
    }

    @GetMapping("/{farmerId}/crops/returns")
    public ResponseEntity<List<CropReturnsDTO>> getCropsReturns(
            @AuthenticationPrincipal UUID userId, @PathVariable Long farmerId,
            @RequestParam int year) {
        List<CropReturnsDTO> result = cropService.getCropsWithReturnsForFinancialYear(userId, farmerId, year);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/{farmerId}")
    public ResponseEntity<CropPerformanceReportDTO> getCropPerformance(
            @AuthenticationPrincipal UUID userId, @PathVariable Long farmerId,
            @RequestParam(required = false) Integer year) {

        return ResponseEntity.ok(cropService.getCropPerformance(userId, farmerId, year));
    }


}
