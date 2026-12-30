package com.farmabook.farmAbook.mandi.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.mandi.dto.CommodityDetailDTO;
import com.farmabook.farmAbook.mandi.dto.DayPriceDTO;
import com.farmabook.farmAbook.mandi.dto.MandiOverviewDTO;
import com.farmabook.farmAbook.mandi.dto.PriceChangesDTO;
import com.farmabook.farmAbook.mandi.enums.PricePeriod;
import com.farmabook.farmAbook.mandi.service.MandiService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Daily prices of the agricultural markets. For every signed-in user. */
@RestController
@RequestMapping("/api/mandi")
public class MandiController {

    private static final int MAX_DAYS = 366;

    private final MandiService mandiService;

    public MandiController(MandiService mandiService) {
        this.mandiService = mandiService;
    }

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<MandiOverviewDTO>> getOverview(
            @AuthenticationPrincipal UUID userId,
            @RequestParam(required = false) UUID stateId, @RequestParam(required = false) UUID districtId) {
        return ApiResponseUtil.success("Mandi prices fetched successfully",
                mandiService.getOverview(userId, stateId, districtId));
    }

    /** What rose and fell the most since a day, a week or a month ago. */
    @GetMapping("/changes")
    public ResponseEntity<ApiResponse<PriceChangesDTO>> getChanges(
            @AuthenticationPrincipal UUID userId,
            @RequestParam(required = false) UUID stateId, @RequestParam(required = false) UUID districtId,
            @RequestParam(defaultValue = "DAY") PricePeriod period) {
        return ApiResponseUtil.success("Price changes fetched successfully",
                mandiService.getChanges(userId, stateId, districtId, period));
    }

    @GetMapping("/commodities/{id}")
    public ResponseEntity<ApiResponse<CommodityDetailDTO>> getCommodity(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID id,
            @RequestParam(required = false) UUID stateId, @RequestParam(required = false) UUID districtId) {
        return ApiResponseUtil.success("Mandi prices fetched successfully",
                mandiService.getCommodity(userId, id, stateId, districtId));
    }

    @GetMapping("/commodities/{id}/trend")
    public ResponseEntity<ApiResponse<List<DayPriceDTO>>> getTrend(
            @PathVariable UUID id, @RequestParam(required = false) UUID marketId,
            @RequestParam(required = false) UUID stateId, @RequestParam(required = false) UUID districtId,
            @RequestParam(required = false) String variety, @RequestParam(required = false) String grade,
            @RequestParam(defaultValue = "30") int days) {
        return ApiResponseUtil.success("Price trend fetched successfully",
                mandiService.getTrend(id, marketId, stateId, districtId, variety, grade,
                        Math.max(1, Math.min(days, MAX_DAYS))));
    }

    @PutMapping("/commodities/{id}/follow")
    public ResponseEntity<ApiResponse<Void>> follow(@AuthenticationPrincipal UUID userId, @PathVariable UUID id) {
        mandiService.follow(userId, id);
        return ApiResponseUtil.success("Commodity followed", null);
    }

    @DeleteMapping("/commodities/{id}/follow")
    public ResponseEntity<ApiResponse<Void>> unfollow(@AuthenticationPrincipal UUID userId, @PathVariable UUID id) {
        mandiService.unfollow(userId, id);
        return ApiResponseUtil.success("Commodity no longer followed", null);
    }
}
