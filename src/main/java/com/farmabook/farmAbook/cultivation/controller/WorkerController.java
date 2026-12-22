package com.farmabook.farmAbook.cultivation.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.cultivation.dto.PaymentUpdateRequest;
import com.farmabook.farmAbook.cultivation.dto.WorkerDTO;
import com.farmabook.farmAbook.cultivation.service.WorkerService;

import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/workers")
public class WorkerController {

    @Autowired
    private WorkerService workerService;

    @PostMapping("/investment/{investmentId}")
    public ResponseEntity<ApiResponse<WorkerDTO>> createWorker(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID investmentId,
            @Valid @RequestBody WorkerDTO dto) {
        WorkerDTO created = workerService.createWorker(userId, investmentId, dto);
        return ApiResponseUtil.success(HttpStatus.CREATED, "Worker added successfully", created);
    }

    @PostMapping("/investment/{investmentId}/bulk")
    public ResponseEntity<ApiResponse<List<WorkerDTO>>> addWorkersBulk(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID investmentId,
            @Valid @RequestBody List<WorkerDTO> workers) {
        List<WorkerDTO> created = workerService.addWorkersToInvestment(userId, investmentId, workers);
        return ApiResponseUtil.success(HttpStatus.CREATED, "Workers added successfully", created);
    }

    @GetMapping("/investment/{investmentId}")
    public ResponseEntity<ApiResponse<List<WorkerDTO>>> getWorkersByInvestment(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID investmentId) {
        return ApiResponseUtil.success(HttpStatus.OK, "Workers fetched successfully",
                workerService.getWorkersByInvestment(userId, investmentId));
    }

    @GetMapping("/{workerId}")
    public ResponseEntity<ApiResponse<WorkerDTO>> getWorkerById(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID workerId) {
        return ApiResponseUtil.success(HttpStatus.OK, "Worker fetched successfully",
                workerService.getWorkerById(userId, workerId));
    }

    @DeleteMapping("/{workerId}")
    public ResponseEntity<ApiResponse<Void>> deleteWorker(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID workerId) {
        workerService.deleteWorker(userId, workerId);
        return ApiResponseUtil.success(HttpStatus.OK, "Worker deleted successfully", null);
    }

    @PatchMapping("/{workerId}/payment")
    public ResponseEntity<ApiResponse<WorkerDTO>> updatePaymentStatus(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID workerId,
            @RequestParam boolean paymentDone) {
        return ApiResponseUtil.success(HttpStatus.OK, "Payment status updated",
                workerService.updatePaymentStatus(userId, workerId, paymentDone));
    }

    @PatchMapping("/investment/{investmentId}/payments")
    public ResponseEntity<ApiResponse<List<WorkerDTO>>> batchUpdatePayments(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID investmentId,
            @RequestBody PaymentUpdateRequest request) {
        return ApiResponseUtil.success(HttpStatus.OK, "Payment statuses updated",
                workerService.updateWorkersPaymentStatus(userId, investmentId, request.getWorkerIds(), request.isPaymentDone()));
    }
}