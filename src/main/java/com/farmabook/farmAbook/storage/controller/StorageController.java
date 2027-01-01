package com.farmabook.farmAbook.storage.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.storage.dto.StorageCardDTO;
import com.farmabook.farmAbook.storage.dto.StorageDetailDTO;
import com.farmabook.farmAbook.storage.dto.StorageOpenDTO;
import com.farmabook.farmAbook.storage.dto.StoragePictureDTO;
import com.farmabook.farmAbook.storage.dto.StorageRequestDTO;
import com.farmabook.farmAbook.storage.dto.StorageTypeDTO;
import com.farmabook.farmAbook.storage.enums.StorageSort;
import com.farmabook.farmAbook.storage.service.StorageService;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Cold storages and warehouses: finding them, and offering own ones. */
@RestController
@RequestMapping("/api/storage")
public class StorageController {

    private static final int WIDEST = 500;

    private final StorageService storageService;

    public StorageController(StorageService storageService) {
        this.storageService = storageService;
    }

    @GetMapping("/types")
    public ResponseEntity<ApiResponse<List<StorageTypeDTO>>> getTypes() {
        return ApiResponseUtil.success("Kinds fetched successfully", storageService.getTypes());
    }

    /** With a quantity only storages that have the space free for the months from the day on. */
    @GetMapping
    public ResponseEntity<ApiResponse<PageDTO<StorageCardDTO>>> search(
            @RequestParam String pincode, @RequestParam(defaultValue = "100") int radius,
            @RequestParam(required = false) String type, @RequestParam(required = false) BigDecimal quantity,
            @RequestParam(required = false) LocalDate from, @RequestParam(defaultValue = "1") int months,
            @RequestParam(required = false) String text, @RequestParam(defaultValue = "NEAREST") StorageSort sort,
            @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Storages fetched successfully", storageService.search(
                pincode, Math.min(radius, WIDEST), type, quantity, from, Math.min(months, 24), text, sort, page));
    }

    @GetMapping("/mine")
    public ResponseEntity<ApiResponse<List<StorageCardDTO>>> getMine(@AuthenticationPrincipal UUID userId) {
        return ApiResponseUtil.success("Storages fetched successfully", storageService.getMine(userId));
    }

    @GetMapping("/{storageId}")
    public ResponseEntity<ApiResponse<StorageDetailDTO>> getOne(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID storageId,
            @RequestParam(required = false) String pincode) {
        return ApiResponseUtil.success("Storage fetched successfully",
                storageService.getDetail(userId, storageId, pincode));
    }

    /** Free quintals for the months from the day on. */
    @GetMapping("/{storageId}/free")
    public ResponseEntity<ApiResponse<BigDecimal>> getFree(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID storageId, @RequestParam LocalDate from,
            @RequestParam(defaultValue = "1") int months) {
        return ApiResponseUtil.success("Space fetched successfully",
                storageService.getFree(userId, storageId, from, Math.min(months, 24)));
    }

    /** Answers with the id of the new storage. */
    @PostMapping
    public ResponseEntity<ApiResponse<UUID>> create(
            @AuthenticationPrincipal UUID userId, @RequestBody @Valid StorageRequestDTO dto) {
        return ApiResponseUtil.success(HttpStatus.CREATED, "Storage added", storageService.create(userId, dto));
    }

    @PutMapping("/{storageId}")
    public ResponseEntity<ApiResponse<Void>> update(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID storageId, @RequestBody @Valid StorageRequestDTO dto) {
        storageService.update(userId, storageId, dto);
        return ApiResponseUtil.success("Storage saved", null);
    }

    @PostMapping("/{storageId}/open")
    public ResponseEntity<ApiResponse<Void>> setOpen(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID storageId, @RequestBody @Valid StorageOpenDTO dto) {
        storageService.setOpen(userId, storageId, dto.open());
        return ApiResponseUtil.success("Storage saved", null);
    }

    @PostMapping("/{storageId}/photos")
    public ResponseEntity<ApiResponse<UUID>> addPhoto(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID storageId, @RequestBody @Valid StoragePictureDTO dto) {
        return ApiResponseUtil.success(HttpStatus.CREATED, "Photo added", storageService.addPhoto(userId, storageId, dto));
    }

    @DeleteMapping("/{storageId}/photos/{photoId}")
    public ResponseEntity<ApiResponse<Void>> deletePhoto(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID storageId, @PathVariable UUID photoId) {
        storageService.deletePhoto(userId, storageId, photoId);
        return ApiResponseUtil.success("Photo deleted", null);
    }

    @GetMapping("/photos/{photoId}")
    public ResponseEntity<ApiResponse<StoragePictureDTO>> getPhoto(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID photoId, Authentication authentication) {
        return ApiResponseUtil.success("Photo fetched successfully", storageService.getPhoto(userId, photoId,
                authentication.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"))));
    }
}
