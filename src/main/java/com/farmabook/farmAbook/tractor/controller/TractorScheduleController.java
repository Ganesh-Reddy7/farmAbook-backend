package com.farmabook.farmAbook.tractor.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.tractor.dto.BookingJobDTO;
import com.farmabook.farmAbook.tractor.dto.CreateScheduleRequest;
import com.farmabook.farmAbook.tractor.dto.TractorScheduleResponse;
import com.farmabook.farmAbook.tractor.enums.TractorScheduleStatus;
import com.farmabook.farmAbook.tractor.service.TractorScheduleService;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/tractor/schedule")
@RequiredArgsConstructor
public class TractorScheduleController {

    private final TractorScheduleService service;

    @PostMapping
    public ResponseEntity<ApiResponse<Void>> create(
            @AuthenticationPrincipal UUID userId,
            @RequestBody CreateScheduleRequest request
    ) {
        try {
            service.createSchedule(userId, request);
            return ApiResponseUtil.success(
                    "Tractor schedule created successfully",
                    null
            );

        } catch (AccessDeniedException | BusinessRuleException | ResourceNotFoundException e) {
            throw e; // let GlobalExceptionHandler return 403, 409 or 404
        } catch (Exception e) {
            return ApiResponseUtil.error(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Failed to create tractor schedule",
                    "");
        }
    }

    @GetMapping("/farmer/{farmerId}")
    public ResponseEntity<ApiResponse<List<TractorScheduleResponse>>> getByFarmer(
            @AuthenticationPrincipal UUID userId,
            @PathVariable Long farmerId
    ) {
        List<TractorScheduleResponse> schedules = service.getSchedulesByFarmer(userId, farmerId);

        return ApiResponseUtil.success(
                "Schedules fetched successfully",
                schedules
        );
    }

    @GetMapping("/farmer/status/{farmerId}")
    public ResponseEntity<ApiResponse<List<TractorScheduleResponse>>> getByFarmer(
            @AuthenticationPrincipal UUID userId,
            @PathVariable Long farmerId,
            @RequestParam(required = false) TractorScheduleStatus status
    ) {
        List<TractorScheduleResponse> data = service.getSchedulesByFarmer(userId, farmerId, status);

        return ApiResponseUtil.success(
                "Schedules fetched successfully",
                data
        );
    }

    /** The job of a booked service, empty without one. */
    @GetMapping("/booking/{bookingId}")
    public ResponseEntity<ApiResponse<BookingJobDTO>> getByBooking(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID bookingId) {
        return ApiResponseUtil.success("Job fetched successfully", service.getJobOfBooking(userId, bookingId));
    }

    @PatchMapping("/{scheduleId}/updateStatus")
    public ResponseEntity<ApiResponse<TractorScheduleResponse>> updateStatus(
            @AuthenticationPrincipal UUID userId,
            @PathVariable Long scheduleId,
            @RequestParam TractorScheduleStatus status
    ) {
        TractorScheduleResponse updated = service.updateScheduleStatus(userId, scheduleId, status);
        return ApiResponseUtil.success("Status updated successfully", updated);
    }
}
