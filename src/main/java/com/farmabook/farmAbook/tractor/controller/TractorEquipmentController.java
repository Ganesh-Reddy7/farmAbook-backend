package com.farmabook.farmAbook.tractor.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.tractor.dto.EquipmentDTO;
import com.farmabook.farmAbook.tractor.dto.EquipmentRequestDTO;
import com.farmabook.farmAbook.tractor.service.TractorEquipmentService;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/tractor-equipment")
public class TractorEquipmentController {

    private final TractorEquipmentService equipmentService;

    public TractorEquipmentController(TractorEquipmentService equipmentService) {
        this.equipmentService = equipmentService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<EquipmentDTO>>> getMine(@AuthenticationPrincipal UUID userId) {
        return ApiResponseUtil.success("Equipment fetched successfully", equipmentService.getMine(userId));
    }

    /** Answers with the id of the new equipment. */
    @PostMapping
    public ResponseEntity<ApiResponse<UUID>> add(
            @AuthenticationPrincipal UUID userId, @RequestBody @Valid EquipmentRequestDTO dto) {
        return ApiResponseUtil.success(HttpStatus.CREATED, "Equipment added", equipmentService.add(userId, dto));
    }

    @PutMapping("/{equipmentId}")
    public ResponseEntity<ApiResponse<Void>> update(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID equipmentId,
            @RequestBody @Valid EquipmentRequestDTO dto) {
        equipmentService.update(userId, equipmentId, dto);
        return ApiResponseUtil.success("Equipment changed", null);
    }

    @DeleteMapping("/{equipmentId}")
    public ResponseEntity<ApiResponse<Void>> remove(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID equipmentId) {
        equipmentService.remove(userId, equipmentId);
        return ApiResponseUtil.success("Equipment removed", null);
    }
}
