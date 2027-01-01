package com.farmabook.farmAbook.storage.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.storage.dto.StorageDecisionDTO;
import com.farmabook.farmAbook.storage.dto.StoragePictureDTO;
import com.farmabook.farmAbook.storage.dto.StorageReviewItemDTO;
import com.farmabook.farmAbook.storage.enums.StorageStatus;
import com.farmabook.farmAbook.storage.service.StorageAdminService;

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
@RequestMapping("/api/storage/admin")
@PreAuthorize("hasRole('ADMIN')")
public class StorageAdminController {

    private final StorageAdminService adminService;

    public StorageAdminController(StorageAdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/storages")
    public ResponseEntity<ApiResponse<PageDTO<StorageReviewItemDTO>>> getStorages(
            @RequestParam(defaultValue = "PENDING") StorageStatus status, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Storages fetched successfully", adminService.getStorages(status, page));
    }

    @GetMapping("/storages/{storageId}/document")
    public ResponseEntity<ApiResponse<StoragePictureDTO>> getDocument(@PathVariable UUID storageId) {
        return ApiResponseUtil.success("Document fetched successfully", adminService.getDocument(storageId));
    }

    @PostMapping("/storages/{storageId}/decision")
    public ResponseEntity<ApiResponse<Void>> decide(
            @PathVariable UUID storageId, @RequestBody @Valid StorageDecisionDTO dto) {
        adminService.decide(storageId, dto);
        return ApiResponseUtil.success("Decision saved", null);
    }
}
