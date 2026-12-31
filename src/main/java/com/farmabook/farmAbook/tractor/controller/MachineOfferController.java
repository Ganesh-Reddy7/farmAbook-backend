package com.farmabook.farmAbook.tractor.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.tractor.dto.MachineOfferDTO;
import com.farmabook.farmAbook.tractor.dto.MachineOfferRequestDTO;
import com.farmabook.farmAbook.tractor.dto.MachineRentDTO;
import com.farmabook.farmAbook.tractor.service.MachineOfferService;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** The own tractors and equipment in Rent & Buy. */
@RestController
@RequestMapping("/api/tractor-offers")
public class MachineOfferController {

    private final MachineOfferService machineOfferService;

    public MachineOfferController(MachineOfferService machineOfferService) {
        this.machineOfferService = machineOfferService;
    }

    /** What is offered now. */
    @GetMapping
    public ResponseEntity<ApiResponse<List<MachineOfferDTO>>> getOpen(@AuthenticationPrincipal UUID userId) {
        return ApiResponseUtil.success("Offers fetched successfully", machineOfferService.getOpen(userId));
    }

    /** Answers with the id of the new item. */
    @PostMapping
    public ResponseEntity<ApiResponse<UUID>> offer(
            @AuthenticationPrincipal UUID userId, @RequestBody @Valid MachineOfferRequestDTO dto) {
        return ApiResponseUtil.success(HttpStatus.CREATED, "Item added", machineOfferService.offer(userId, dto));
    }

    /** The machine of a finished rent. Null when the deal was about something else. */
    @GetMapping("/of-deal/{dealId}")
    public ResponseEntity<ApiResponse<MachineRentDTO>> getRent(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID dealId) {
        return ApiResponseUtil.success("Rent fetched successfully", machineOfferService.getRent(userId, dealId));
    }
}
