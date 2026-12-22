package com.farmabook.farmAbook.cultivation.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.cultivation.dto.CropProfitReportDTO;
import com.farmabook.farmAbook.cultivation.dto.FinancialYearReportDTO;
import com.farmabook.farmAbook.cultivation.service.CultivationReportService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/cultivation-reports")
public class CultivationReportController {

    private final CultivationReportService cultivationReportService;

    public CultivationReportController(CultivationReportService cultivationReportService) {
        this.cultivationReportService = cultivationReportService;
    }

    // Use the same start and end year for a single year (dashboard)
    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<List<FinancialYearReportDTO>>> getYearlyOverview(
            @AuthenticationPrincipal UUID userId,
            @RequestParam int startYear,
            @RequestParam int endYear) {
        return ApiResponseUtil.success("Report fetched successfully",
                cultivationReportService.getYearlyOverview(userId, startYear, endYear));
    }

    // Leave year out for all time
    @GetMapping("/crops")
    public ResponseEntity<ApiResponse<CropProfitReportDTO>> getCropProfits(
            @AuthenticationPrincipal UUID userId,
            @RequestParam(required = false) Integer year) {
        return ApiResponseUtil.success("Report fetched successfully",
                cultivationReportService.getCropProfits(userId, year));
    }
}
