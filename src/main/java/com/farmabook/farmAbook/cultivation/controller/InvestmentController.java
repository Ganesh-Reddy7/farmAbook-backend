package com.farmabook.farmAbook.cultivation.controller;

import com.farmabook.farmAbook.cultivation.dto.InvestmentSplitRequestDTO;
import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.cultivation.dto.InvestmentCreateRequestDTO;
import com.farmabook.farmAbook.cultivation.dto.InvestmentDTO;
import com.farmabook.farmAbook.cultivation.dto.InvestmentWithWorkersRequestDTO;
import com.farmabook.farmAbook.cultivation.dto.YearlyInvestmentSummaryDTO;
import com.farmabook.farmAbook.cultivation.service.InvestmentService;

import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/investments")
public class InvestmentController {

    @Autowired
    private InvestmentService investmentService;

    @PostMapping
    public ResponseEntity<ApiResponse<InvestmentDTO>> createInvestment(
            @AuthenticationPrincipal UUID userId,
            @RequestParam Double amount,
            @Valid @RequestBody InvestmentCreateRequestDTO dto) {

        InvestmentDTO created = investmentService.createInvestment(userId, amount, dto);
        return ApiResponseUtil.success(HttpStatus.CREATED, "Investment created successfully", created);
    }

    /** One cost for several crops: creates one investment per crop. */
    @PostMapping("/split")
    public ResponseEntity<ApiResponse<List<InvestmentDTO>>> createSplitInvestment(
            @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody InvestmentSplitRequestDTO dto) {
        return ApiResponseUtil.success(HttpStatus.CREATED, "Investments created successfully",
                investmentService.createSplitInvestment(userId, dto));
    }

    @PostMapping("/create-with-workers")
    public ResponseEntity<ApiResponse<InvestmentDTO>> createInvestmentWithWorkers(
            @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody InvestmentWithWorkersRequestDTO dto) {

        InvestmentDTO created = investmentService.createInvestmentWithWorkers(userId, dto);
        return ApiResponseUtil.success(HttpStatus.CREATED, "Investment with workers created successfully", created);
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<InvestmentDTO>>> getMyInvestments(
            @AuthenticationPrincipal UUID userId) {
        return ApiResponseUtil.success(HttpStatus.OK, "Investments fetched successfully",
                investmentService.getMyInvestments(userId));
    }

    @GetMapping("/{investmentId}")
    public ResponseEntity<ApiResponse<InvestmentDTO>> getInvestmentById(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID investmentId) {
        return ApiResponseUtil.success(HttpStatus.OK, "Investment fetched successfully",
                investmentService.getInvestmentById(userId, investmentId));
    }

    /** Of a booked service, one per crop. Empty when its cost was not added yet. */
    @GetMapping("/of-booking/{bookingId}")
    public ResponseEntity<ApiResponse<List<InvestmentDTO>>> getInvestmentsOfBooking(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID bookingId) {
        return ApiResponseUtil.success(HttpStatus.OK, "Investments fetched successfully",
                investmentService.getInvestmentsOfBooking(userId, bookingId));
    }

    /** Of a rent paid in Rent & Buy, one per crop. Empty when it was not added yet. */
    @GetMapping("/of-deal/{dealId}")
    public ResponseEntity<ApiResponse<List<InvestmentDTO>>> getInvestmentsOfDeal(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID dealId) {
        return ApiResponseUtil.success(HttpStatus.OK, "Investments fetched successfully",
                investmentService.getInvestmentsOfDeal(userId, dealId));
    }

    /** Of a storage, one per crop. Empty when it was not added yet. */
    @GetMapping("/of-storage/{bookingId}")
    public ResponseEntity<ApiResponse<List<InvestmentDTO>>> getInvestmentsOfStorage(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID bookingId) {
        return ApiResponseUtil.success(HttpStatus.OK, "Investments fetched successfully",
                investmentService.getInvestmentsOfStorage(userId, bookingId));
    }

    /** Of an order of a shop, one per crop. Empty when it was not added yet. */
    @GetMapping("/of-shop-order/{orderId}")
    public ResponseEntity<ApiResponse<List<InvestmentDTO>>> getInvestmentsOfShopOrder(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID orderId) {
        return ApiResponseUtil.success(HttpStatus.OK, "Investments fetched successfully",
                investmentService.getInvestmentsOfShopOrder(userId, orderId));
    }

    /** Of a bought animal, one per crop. Empty when it was not added yet. */
    @GetMapping("/of-livestock/{requestId}")
    public ResponseEntity<ApiResponse<List<InvestmentDTO>>> getInvestmentsOfLivestock(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID requestId) {
        return ApiResponseUtil.success(HttpStatus.OK, "Investments fetched successfully",
                investmentService.getInvestmentsOfLivestock(userId, requestId));
    }

    @DeleteMapping("/{investmentId}")
    public ResponseEntity<ApiResponse<Void>> deleteInvestment(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID investmentId) {
        investmentService.deleteInvestment(userId, investmentId);
        return ApiResponseUtil.success(HttpStatus.OK, "Investment deleted successfully", null);
    }

    @PatchMapping("/{investmentId}/payment")
    public ResponseEntity<ApiResponse<InvestmentDTO>> updatePaymentStatus(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID investmentId,
            @RequestParam boolean paymentDone) {
        return ApiResponseUtil.success(HttpStatus.OK, "Payment status updated",
                investmentService.updatePaymentStatus(userId, investmentId, paymentDone));
    }

    @GetMapping("/financial-year/{year}")
    public ResponseEntity<ApiResponse<List<InvestmentDTO>>> getByFinancialYear(
            @AuthenticationPrincipal UUID userId,
            @PathVariable int year) {
        return ApiResponseUtil.success(HttpStatus.OK, "Investments fetched successfully",
                investmentService.getMyInvestmentsByFinancialYear(userId, year));
    }

    @GetMapping("/financial-year/range/summary")
    public ResponseEntity<ApiResponse<List<YearlyInvestmentSummaryDTO>>> getYearlySummary(
            @AuthenticationPrincipal UUID userId,
            @RequestParam int startYear,
            @RequestParam int endYear) {
        return ApiResponseUtil.success(HttpStatus.OK, "Yearly summary fetched successfully",
                investmentService.getYearlySummary(userId, startYear, endYear));
    }

    @GetMapping("/crop-cycle/{cycleId}")
    public ResponseEntity<ApiResponse<List<InvestmentDTO>>> getInvestmentsByCycle(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID cycleId) {
        return ApiResponseUtil.success(HttpStatus.OK, "Investments fetched successfully",
                investmentService.getInvestmentsByCycle(userId, cycleId));
    }

    @GetMapping("/crop-cycle/{cycleId}/year/{year}")
    public ResponseEntity<ApiResponse<List<InvestmentDTO>>> getInvestmentsByCycleAndYear(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID cycleId,
            @PathVariable int year) {
        return ApiResponseUtil.success(HttpStatus.OK, "Investments fetched successfully",
                investmentService.getInvestmentsByCycleAndYear(userId, cycleId, year));
    }

}
