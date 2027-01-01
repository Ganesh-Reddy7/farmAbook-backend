package com.farmabook.farmAbook.trends.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.cultivation.enums.Season;
import com.farmabook.farmAbook.trends.dto.CropTrendDTO;
import com.farmabook.farmAbook.trends.dto.CropTrendsDTO;
import com.farmabook.farmAbook.trends.enums.AreaLevel;
import com.farmabook.farmAbook.trends.enums.TrendSource;
import com.farmabook.farmAbook.trends.service.CropTrendService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** What is sown around the farmer. The places are always the farmer's own ones. */
@RestController
@RequestMapping("/api/trends/crops")
public class CropTrendController {

    private final CropTrendService service;

    public CropTrendController(CropTrendService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<CropTrendsDTO>> getTrends(
            @AuthenticationPrincipal UUID userId, @RequestParam(defaultValue = "AGRIVO") TrendSource source,
            @RequestParam(required = false) AreaLevel level, @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Season season) {
        return ApiResponseUtil.success("Crop trends fetched successfully",
                service.getTrends(userId, source, level, year, season));
    }

    @GetMapping("/{cropId}")
    public ResponseEntity<ApiResponse<CropTrendDTO>> getTrend(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID cropId,
            @RequestParam(defaultValue = "AGRIVO") TrendSource source, @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Season season) {
        return ApiResponseUtil.success("Crop trend fetched successfully",
                service.getTrend(userId, cropId, source, year, season));
    }
}
