package com.farmabook.farmAbook.booking.controller;

import com.farmabook.farmAbook.booking.dto.DayOffDTO;
import com.farmabook.farmAbook.booking.dto.MyServicesDTO;
import com.farmabook.farmAbook.booking.dto.OfferingOpenDTO;
import com.farmabook.farmAbook.booking.dto.OfferingRequestDTO;
import com.farmabook.farmAbook.booking.dto.ProviderRequestDTO;
import com.farmabook.farmAbook.booking.service.ServiceProviderService;
import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** What the user offers. Saving the profile makes any user a provider. */
@RestController
@RequestMapping("/api/services/mine")
public class MyServicesController {

    private final ServiceProviderService providerService;

    public MyServicesController(ServiceProviderService providerService) {
        this.providerService = providerService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<MyServicesDTO>> get(@AuthenticationPrincipal UUID userId) {
        return ApiResponseUtil.success("Services fetched successfully", providerService.getMine(userId));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<MyServicesDTO>> save(
            @AuthenticationPrincipal UUID userId, @RequestBody @Valid ProviderRequestDTO dto) {
        return ApiResponseUtil.success("Profile saved", providerService.saveMine(userId, dto));
    }

    @PutMapping("/{typeCode}")
    public ResponseEntity<ApiResponse<MyServicesDTO>> saveOffering(
            @AuthenticationPrincipal UUID userId, @PathVariable String typeCode, @RequestBody @Valid OfferingRequestDTO dto) {
        return ApiResponseUtil.success("Service saved", providerService.saveOffering(userId, typeCode, dto));
    }

    @PostMapping("/{typeCode}/open")
    public ResponseEntity<ApiResponse<Void>> setOpen(
            @AuthenticationPrincipal UUID userId, @PathVariable String typeCode, @RequestBody @Valid OfferingOpenDTO dto) {
        providerService.setOpen(userId, typeCode, dto.open());
        return ApiResponseUtil.success("Service saved", null);
    }

    @PostMapping("/days-off")
    public ResponseEntity<ApiResponse<Void>> setDayOff(
            @AuthenticationPrincipal UUID userId, @RequestBody @Valid DayOffDTO dto) {
        providerService.setDayOff(userId, dto.day(), dto.off());
        return ApiResponseUtil.success("Day saved", null);
    }
}
