package com.farmabook.farmAbook.livestock.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.livestock.dto.ListingDecisionDTO;
import com.farmabook.farmAbook.livestock.dto.ListingReviewDTO;
import com.farmabook.farmAbook.livestock.dto.PhotoDataDTO;
import com.farmabook.farmAbook.livestock.service.LivestockAdminService;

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
@RequestMapping("/api/livestock/admin")
@PreAuthorize("hasRole('ADMIN')")
public class LivestockAdminController {

    private final LivestockAdminService adminService;

    public LivestockAdminController(LivestockAdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/animals")
    public ResponseEntity<ApiResponse<PageDTO<ListingReviewDTO>>> getAnimals(
            @RequestParam(defaultValue = "false") boolean removed, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Animals fetched successfully", adminService.getAnimals(removed, page));
    }

    @GetMapping("/wanted")
    public ResponseEntity<ApiResponse<PageDTO<ListingReviewDTO>>> getWanted(
            @RequestParam(defaultValue = "false") boolean removed, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Wanted posts fetched successfully", adminService.getWanted(removed, page));
    }

    @GetMapping("/photos/{photoId}")
    public ResponseEntity<ApiResponse<PhotoDataDTO>> getPhoto(@PathVariable UUID photoId) {
        return ApiResponseUtil.success("Photo fetched successfully", adminService.getPhoto(photoId));
    }

    @PostMapping("/animals/{animalId}/decision")
    public ResponseEntity<ApiResponse<Void>> decideAnimal(
            @PathVariable UUID animalId, @RequestBody @Valid ListingDecisionDTO dto) {
        adminService.decideAnimal(animalId, dto);
        return ApiResponseUtil.success("Decision saved", null);
    }

    @PostMapping("/wanted/{wantedId}/decision")
    public ResponseEntity<ApiResponse<Void>> decideWanted(
            @PathVariable UUID wantedId, @RequestBody @Valid ListingDecisionDTO dto) {
        adminService.decideWanted(wantedId, dto);
        return ApiResponseUtil.success("Decision saved", null);
    }
}
