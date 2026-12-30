package com.farmabook.farmAbook.booking.controller;

import com.farmabook.farmAbook.booking.dto.DocumentDTO;
import com.farmabook.farmAbook.booking.dto.OfferingDecisionDTO;
import com.farmabook.farmAbook.booking.dto.OfferingReviewDTO;
import com.farmabook.farmAbook.booking.dto.PageDTO;
import com.farmabook.farmAbook.booking.enums.OfferingStatus;
import com.farmabook.farmAbook.booking.service.ServiceAdminService;
import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/services/admin")
@PreAuthorize("hasRole('ADMIN')")
public class ServiceAdminController {

    private final ServiceAdminService adminService;

    public ServiceAdminController(ServiceAdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/offerings")
    public ResponseEntity<ApiResponse<PageDTO<OfferingReviewDTO>>> getOfferings(
            @RequestParam(defaultValue = "PENDING") OfferingStatus status, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Services fetched successfully", adminService.getOfferings(status, page));
    }

    @GetMapping("/offerings/{offeringId}/document")
    public ResponseEntity<ApiResponse<DocumentDTO>> getDocument(@PathVariable UUID offeringId) {
        return ApiResponseUtil.success("Document fetched successfully", adminService.getDocument(offeringId));
    }

    @PostMapping("/offerings/{offeringId}/decision")
    public ResponseEntity<ApiResponse<Void>> decide(
            @PathVariable UUID offeringId, @RequestBody @Valid OfferingDecisionDTO dto) {
        adminService.decide(offeringId, dto);
        return ApiResponseUtil.success("Decision saved", null);
    }
}
