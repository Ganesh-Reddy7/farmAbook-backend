package com.farmabook.farmAbook.exchange.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.exchange.dto.ItemDecisionDTO;
import com.farmabook.farmAbook.exchange.dto.ItemReviewDTO;
import com.farmabook.farmAbook.exchange.dto.PhotoDataDTO;
import com.farmabook.farmAbook.exchange.service.ExchangeAdminService;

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
@RequestMapping("/api/exchange/admin")
@PreAuthorize("hasRole('ADMIN')")
public class ExchangeAdminController {

    private final ExchangeAdminService adminService;

    public ExchangeAdminController(ExchangeAdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/items")
    public ResponseEntity<ApiResponse<PageDTO<ItemReviewDTO>>> getItems(
            @RequestParam(defaultValue = "false") boolean removed, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Items fetched successfully", adminService.getItems(removed, page));
    }

    @GetMapping("/photos/{photoId}")
    public ResponseEntity<ApiResponse<PhotoDataDTO>> getPhoto(@PathVariable UUID photoId) {
        return ApiResponseUtil.success("Photo fetched successfully", adminService.getPhoto(photoId));
    }

    @PostMapping("/items/{itemId}/decision")
    public ResponseEntity<ApiResponse<Void>> decide(@PathVariable UUID itemId, @RequestBody @Valid ItemDecisionDTO dto) {
        adminService.decide(itemId, dto);
        return ApiResponseUtil.success("Decision saved", null);
    }
}
