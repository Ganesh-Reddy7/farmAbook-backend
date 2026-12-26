package com.farmabook.farmAbook.farmer.controller;

import com.farmabook.farmAbook.farmer.dto.FarmerDetailsUpdateDTO;
import com.farmabook.farmAbook.farmer.dto.FarmerProfileDTO;
import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.farmer.dto.FarmerDTO;
import com.farmabook.farmAbook.farmer.dto.FarmerProfileUpdateDTO;
import com.farmabook.farmAbook.farmer.dto.FarmerResponseDTO;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.farmer.service.FarmerService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/farmers")
public class FarmerController {

    private final FarmerService farmerService;
    private final FarmerAccessService farmerAccess;

    public FarmerController(FarmerService farmerService, FarmerAccessService farmerAccess) {
        this.farmerAccess = farmerAccess;
        this.farmerService = farmerService;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<FarmerDTO> createFarmer(@Valid @RequestBody FarmerDTO farmerDTO) {
        FarmerDTO created = farmerService.createFarmer(farmerDTO);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<FarmerDTO>> getAllFarmers() {
        return ResponseEntity.ok(farmerService.getAllFarmers());
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<FarmerProfileDTO>> getMyProfile(@AuthenticationPrincipal UUID userId) {
        return ApiResponseUtil.success("Farmer details fetched successfully", farmerService.getMyProfile(userId));
    }

    @PatchMapping("/me")
    public ResponseEntity<ApiResponse<FarmerProfileDTO>> updateMyProfile(
            @AuthenticationPrincipal UUID userId,
            @RequestBody @Valid FarmerDetailsUpdateDTO dto) {
        return ApiResponseUtil.success("Farmer details updated successfully",
                farmerService.updateMyProfile(userId, dto));
    }

    @GetMapping("/{id}")
    public ResponseEntity<FarmerDTO> getFarmerById(
            @AuthenticationPrincipal UUID userId, HttpServletRequest request, @PathVariable Long id) {
        if (!request.isUserInRole("ADMIN")) {
            farmerAccess.requireOwnFarmer(userId, id);
        }
        return ResponseEntity.ok(farmerService.getFarmerById(id));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteFarmer(@PathVariable Long id) {
        farmerService.deleteFarmer(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/updatePersonalDetails")
    public ResponseEntity<ApiResponse<FarmerResponseDTO>> updateMyFarmerDetails(
            @AuthenticationPrincipal UUID userId,
            @RequestBody @Valid FarmerProfileUpdateDTO dto) {
        FarmerResponseDTO response = farmerService.completePersonalDetails(userId, dto);
        return ApiResponseUtil.success(HttpStatus.OK, "Farmer details updated successfully", response);
    }
}
