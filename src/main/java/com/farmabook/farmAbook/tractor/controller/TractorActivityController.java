package com.farmabook.farmAbook.tractor.controller;

import com.farmabook.farmAbook.tractor.dto.ActivityTrendRangeResponse;
import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.tractor.dto.ActivityEquipmentDTO;
import com.farmabook.farmAbook.tractor.dto.ActivityFuelDTO;
import com.farmabook.farmAbook.tractor.dto.ClientActivitySummaryDTO;
import com.farmabook.farmAbook.tractor.dto.TractorActivityDTO;
import com.farmabook.farmAbook.tractor.entity.TractorActivity;
import com.farmabook.farmAbook.tractor.service.TractorActivityService;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/tractor-activities")
public class TractorActivityController {

    private final TractorActivityService activityService;

    public TractorActivityController(TractorActivityService activityService) {
        this.activityService = activityService;
    }

    // 1️⃣ Create a new activity (farmerId is included in DTO)
    @PostMapping("/create")
    public ResponseEntity<TractorActivityDTO> createActivity(@AuthenticationPrincipal UUID userId, @RequestBody @Valid TractorActivityDTO dto) {
        TractorActivity activity = activityService.createActivity(userId, dto);
        return ResponseEntity.ok(activityService.toDTO(activity));
    }

    // 2️⃣ Add (partial or full) payment to existing activity
    @PostMapping("/add-payment")
    public ResponseEntity<TractorActivityDTO> addPayment(
            @AuthenticationPrincipal UUID userId,
            @RequestParam Long activityId,
            @RequestParam Double paymentAmount
    ) {
        TractorActivity updated = activityService.addPayment(userId, activityId, paymentAmount);
        return ResponseEntity.ok(activityService.toDTO(updated));
    }

    /** Sets, changes or clears the equipment of a saved return. */
    @PutMapping("/{id}/equipment")
    public ResponseEntity<ApiResponse<Void>> setEquipment(
            @AuthenticationPrincipal UUID userId, @PathVariable Long id, @RequestBody @Valid ActivityEquipmentDTO dto) {
        activityService.setEquipment(userId, id, dto.equipmentId());
        return ApiResponseUtil.success("Equipment changed", null);
    }

    /** Sets, corrects or clears the diesel of a saved return. */
    @PutMapping("/{id}/fuel")
    public ResponseEntity<ApiResponse<Void>> setFuel(
            @AuthenticationPrincipal UUID userId, @PathVariable Long id, @RequestBody @Valid ActivityFuelDTO dto) {
        activityService.setFuel(userId, id, dto.litres());
        return ApiResponseUtil.success("Diesel changed", null);
    }

    // 3️⃣ Get activities for a given tractor
    @GetMapping("/tractor/{tractorId}")
    public ResponseEntity<List<TractorActivityDTO>> getByTractor(@AuthenticationPrincipal UUID userId, @PathVariable Long tractorId) {
        List<TractorActivityDTO> activities = activityService.getActivitiesByTractor(userId, tractorId);
        return ResponseEntity.ok(activities);
    }

    // 4️⃣ Get activities for a given farmer
    @GetMapping("/farmer/{farmerId}")
    public ResponseEntity<List<TractorActivityDTO>> getByFarmer(@AuthenticationPrincipal UUID userId, @PathVariable Long farmerId) {
        List<TractorActivityDTO> activities = activityService.getActivitiesByFarmer(userId, farmerId);
        return ResponseEntity.ok(activities);
    }

    @GetMapping("/trend/range/{farmerId}")
    public ResponseEntity<ActivityTrendRangeResponse> getRangeTrend(
            @AuthenticationPrincipal UUID userId,
            @PathVariable Long farmerId,
            @RequestParam int startYear,
            @RequestParam int endYear) {

        return ResponseEntity.ok(
                activityService.getActivityTrendRange(userId, farmerId, startYear, endYear)
        );
    }

    @GetMapping("/farmer/year-month-wise/{farmerId}/activities")
    public ResponseEntity<ClientActivitySummaryDTO> getActivitiesByFarmer(
            @AuthenticationPrincipal UUID userId,
            @PathVariable Long farmerId,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month
    ) {
        ClientActivitySummaryDTO summary = activityService.getActivitiesByFarmer(userId, farmerId, year, month);
        return ResponseEntity.ok(summary);
    }

    // 5️⃣ Delete activity by ID
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteActivity(@AuthenticationPrincipal UUID userId, @PathVariable Long id) {
        activityService.deleteActivity(userId, id);
        return ResponseEntity.noContent().build();
    }
}
