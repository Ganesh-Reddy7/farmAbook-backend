package com.farmabook.farmAbook.land.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.land.dto.ParcelCreateRequestDTO;
import com.farmabook.farmAbook.land.dto.ParcelResponseDTO;
import com.farmabook.farmAbook.land.dto.ParcelStatusResponseDTO;
import com.farmabook.farmAbook.land.enums.AreaUnit;
import com.farmabook.farmAbook.land.service.ParcelService;

import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
@RestController
@RequestMapping("/api/parcels")
public class ParcelController {

    @Autowired ParcelService parcelService;

    @PostMapping("/createParcel")
    public ResponseEntity<ApiResponse<ParcelResponseDTO>> createParcel(
            @AuthenticationPrincipal UUID userId,
            @RequestBody @Valid ParcelCreateRequestDTO dto) {

        ParcelResponseDTO response = parcelService.createParcel(userId, dto);
        return ApiResponseUtil.success(HttpStatus.CREATED, "Parcel added successfully", response);
    }

    @GetMapping("/getParcels")
    public ResponseEntity<ApiResponse<List<ParcelResponseDTO>>> getMyParcels(
            @AuthenticationPrincipal UUID userId) {

        List<ParcelResponseDTO> parcels = parcelService.getMyParcels(userId);
        return ApiResponseUtil.success(HttpStatus.OK, "Parcels fetched successfully", parcels);
    }

    @GetMapping("/area-units")
    public ResponseEntity<ApiResponse<List<AreaUnit>>> getAreaUnits(@RequestParam String stateCode) {
        return ApiResponseUtil.success(HttpStatus.OK, "Area units fetched successfully", parcelService.getAreaUnits(stateCode));
    }

    @DeleteMapping("/parcels/{parcelId}")
    public ResponseEntity<ApiResponse<Void>> deleteParcel(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID parcelId) {

        parcelService.deleteParcel(userId, parcelId);
        return ApiResponseUtil.success(HttpStatus.OK, "Parcel deleted successfully", null);
    }

    @GetMapping("/parcels/status")
    public ResponseEntity<ApiResponse<ParcelStatusResponseDTO>> getParcelStatus(
            @AuthenticationPrincipal UUID userId) {

        ParcelStatusResponseDTO status = parcelService.getParcelStatus(userId);
        return ApiResponseUtil.success(HttpStatus.OK, "Parcel status fetched successfully", status);
    }
}
