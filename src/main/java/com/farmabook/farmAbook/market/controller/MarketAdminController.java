package com.farmabook.farmAbook.market.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.market.dto.AdminOverviewDTO;
import com.farmabook.farmAbook.market.dto.DisputeDTO;
import com.farmabook.farmAbook.market.dto.DisputeDecisionDTO;
import com.farmabook.farmAbook.market.dto.InspectionDTO;
import com.farmabook.farmAbook.market.dto.InspectionResultDTO;
import com.farmabook.farmAbook.market.dto.InspectionRequestDTO;
import com.farmabook.farmAbook.market.dto.NoteDTO;
import com.farmabook.farmAbook.market.dto.OrderDetailDTO;
import com.farmabook.farmAbook.market.dto.OrderSummaryDTO;
import com.farmabook.farmAbook.market.dto.PageDTO;
import com.farmabook.farmAbook.market.dto.PaymentDTO;
import com.farmabook.farmAbook.market.dto.PayoutDTO;
import com.farmabook.farmAbook.market.dto.PayoutPaidDTO;
import com.farmabook.farmAbook.market.dto.VerificationDTO;
import com.farmabook.farmAbook.market.enums.OrderStatus;
import com.farmabook.farmAbook.market.service.MarketAdminService;
import com.farmabook.farmAbook.market.service.OrderFlowService;
import com.farmabook.farmAbook.market.service.OrderQueryService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/market/admin")
@PreAuthorize("hasRole('ADMIN')")
public class MarketAdminController {

    private final MarketAdminService adminService;
    private final OrderFlowService flowService;
    private final OrderQueryService queryService;

    public MarketAdminController(MarketAdminService adminService, OrderFlowService flowService,
                                 OrderQueryService queryService) {
        this.adminService = adminService;
        this.flowService = flowService;
        this.queryService = queryService;
    }

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<AdminOverviewDTO>> getOverview() {
        return ApiResponseUtil.success("Overview fetched successfully", adminService.getOverview());
    }

    @GetMapping("/verifications")
    public ResponseEntity<ApiResponse<List<VerificationDTO>>> getVerifications() {
        return ApiResponseUtil.success("Verifications fetched successfully", adminService.getVerifications());
    }

    @PostMapping("/verifications/{userId}/approve")
    public ResponseEntity<ApiResponse<Void>> approve(@PathVariable UUID userId) {
        adminService.decideVerification(userId, null);
        return ApiResponseUtil.success("Account verified", null);
    }

    @PostMapping("/verifications/{userId}/reject")
    public ResponseEntity<ApiResponse<Void>> reject(@PathVariable UUID userId, @RequestBody @Valid NoteDTO dto) {
        adminService.decideVerification(userId, dto.note());
        return ApiResponseUtil.success("Verification rejected", null);
    }

    @GetMapping("/payments")
    public ResponseEntity<ApiResponse<List<PaymentDTO>>> getPayments() {
        return ApiResponseUtil.success("Payments fetched successfully", adminService.getPayments());
    }

    @PostMapping("/payments/{paymentId}/confirm")
    public ResponseEntity<ApiResponse<Void>> confirmPayment(@PathVariable UUID paymentId) {
        flowService.confirmPayment(paymentId);
        return ApiResponseUtil.success("Payment confirmed", null);
    }

    @PostMapping("/payments/{paymentId}/reject")
    public ResponseEntity<ApiResponse<Void>> rejectPayment(@PathVariable UUID paymentId, @RequestBody @Valid NoteDTO dto) {
        flowService.rejectPayment(paymentId, dto.note());
        return ApiResponseUtil.success("Payment rejected", null);
    }

    @GetMapping("/payouts")
    public ResponseEntity<ApiResponse<List<PayoutDTO>>> getPayouts() {
        return ApiResponseUtil.success("Payouts fetched successfully", adminService.getPayouts());
    }

    @PostMapping("/payouts/{payoutId}/paid")
    public ResponseEntity<ApiResponse<Void>> markPayoutPaid(
            @PathVariable UUID payoutId, @RequestBody @Valid PayoutPaidDTO dto) {
        flowService.markPayoutPaid(payoutId, dto.reference());
        return ApiResponseUtil.success("Payout saved", null);
    }

    @GetMapping("/disputes")
    public ResponseEntity<ApiResponse<List<DisputeDTO>>> getDisputes() {
        return ApiResponseUtil.success("Problems fetched successfully", adminService.getDisputes());
    }

    @PostMapping("/disputes/{orderId}/resolve")
    public ResponseEntity<ApiResponse<Void>> resolveDispute(
            @PathVariable UUID orderId, @RequestBody @Valid DisputeDecisionDTO dto) {
        flowService.resolveDispute(orderId, dto);
        return ApiResponseUtil.success("Problem resolved", null);
    }

    @GetMapping("/inspections")
    @PreAuthorize("hasAnyRole('ADMIN', 'QUALITY_INSPECTOR')")
    public ResponseEntity<ApiResponse<List<InspectionRequestDTO>>> getInspections() {
        return ApiResponseUtil.success("Inspections fetched successfully", adminService.getInspections());
    }

    /** Admins see all finished inspections, inspectors their own. */
    @GetMapping("/inspections/done")
    @PreAuthorize("hasAnyRole('ADMIN', 'QUALITY_INSPECTOR')")
    public ResponseEntity<ApiResponse<PageDTO<InspectionDTO>>> getFinishedInspections(
            @AuthenticationPrincipal UUID userId, HttpServletRequest request,
            @RequestParam(required = false) Boolean passed, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Inspections fetched successfully", adminService.getFinishedInspections(
                request.isUserInRole("ADMIN") ? null : userId, passed, page));
    }

    @PostMapping("/inspections/{listingId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'QUALITY_INSPECTOR')")
    public ResponseEntity<ApiResponse<Void>> saveInspection(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID listingId, @RequestBody @Valid InspectionResultDTO dto) {
        adminService.saveInspection(userId, listingId, dto);
        return ApiResponseUtil.success("Inspection saved", null);
    }

    @GetMapping("/orders")
    public ResponseEntity<ApiResponse<PageDTO<OrderSummaryDTO>>> getOrders(
            @RequestParam List<OrderStatus> status, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Orders fetched successfully", queryService.getByStatus(status, page));
    }

    @GetMapping("/orders/{orderId}")
    public ResponseEntity<ApiResponse<OrderDetailDTO>> getOrder(@PathVariable UUID orderId) {
        return ApiResponseUtil.success("Order fetched successfully", queryService.getDetailForAdmin(orderId));
    }
}
