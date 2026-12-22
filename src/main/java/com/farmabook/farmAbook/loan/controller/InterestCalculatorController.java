package com.farmabook.farmAbook.loan.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.loan.dto.InterestCalculationHistoryDTO;
import com.farmabook.farmAbook.loan.dto.InterestCalculatorRequest;
import com.farmabook.farmAbook.loan.dto.InterestCalculatorResponse;
import com.farmabook.farmAbook.loan.service.InterestCalculatorService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/interest")
public class InterestCalculatorController {

    @Autowired
    private InterestCalculatorService service;

    // -------- SIMPLE INTEREST --------
    @PostMapping("/simple")
    public ResponseEntity<ApiResponse<InterestCalculatorResponse>> calculateSimple(
            @AuthenticationPrincipal UUID userId,
            @RequestBody InterestCalculatorRequest request
    ) {
        InterestCalculatorResponse response = service.calculateSimpleInterest(userId, request);
        return ApiResponseUtil.success(
                "Simple interest calculated successfully",
                response
        );
    }

    @PostMapping("/compound")
    public ResponseEntity<ApiResponse<InterestCalculatorResponse>> calculateCompound(
            @AuthenticationPrincipal UUID userId,
            @RequestBody InterestCalculatorRequest request
    ) {

        InterestCalculatorResponse response = service.calculateCompoundInterest(userId, request);
        return ApiResponseUtil.success(
                "Compound interest calculated successfully",
                response
        );
    }
    @GetMapping("/farmer/{farmerId}/type/{type}")
    public ResponseEntity<ApiResponse<List<InterestCalculationHistoryDTO>>> getHistoryByFarmerAndType(
            @AuthenticationPrincipal UUID userId,
            @PathVariable Long farmerId,
            @PathVariable String type
    ) {
        List<InterestCalculationHistoryDTO> history = service.getHistoryByFarmerAndType(userId, farmerId, type);

        return ApiResponseUtil.success(
                "Interest calculation history fetched successfully",
                history
        );
    }
    @GetMapping("/histroy/{farmerId}")
    public ResponseEntity<ApiResponse<List<InterestCalculationHistoryDTO>>> getHistoryByFarmer(@AuthenticationPrincipal UUID userId, @PathVariable Long farmerId) {
        List<InterestCalculationHistoryDTO> history = service.getHistoryByFarmerId(userId, farmerId);

        return ApiResponseUtil.success(
                "Interest calculation history fetched successfully",
                history
        );
    }
    @DeleteMapping("/deleteHistory/{historyId}")
    public ResponseEntity<ApiResponse<Void>> deleteHistory(
            @AuthenticationPrincipal UUID userId,
            @PathVariable Long historyId
    ) {
        service.deleteHistoryById(userId, historyId);
        return ApiResponseUtil.success(
                "Interest calculation history deleted successfully",
                null
        );
    }
    @DeleteMapping("/deleteHistory/farmer/{farmerId}/type/{type}")
    public ResponseEntity<ApiResponse<Void>> deleteHistoryByFarmerAndType(
            @AuthenticationPrincipal UUID userId,
            @PathVariable Long farmerId,
            @PathVariable String type
    ) {
        service.deleteHistoryByFarmerAndType(userId, farmerId, type);
        return ApiResponseUtil.success(
                "Interest calculation history deleted successfully",
                null
        );
    }

    @DeleteMapping("/deleteHistory/farmer/{farmerId}")
    public ResponseEntity<ApiResponse<Void>> deleteByFarmerId(
            @AuthenticationPrincipal UUID userId,
            @PathVariable Long farmerId
    ) {
        service.deleteByFarmerId(userId, farmerId);
        return ApiResponseUtil.success(
                "Interest calculation history deleted successfully",
                null
        );
    }
}
