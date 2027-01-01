package com.farmabook.farmAbook.shop.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.shop.dto.LicenceDecisionDTO;
import com.farmabook.farmAbook.shop.dto.LicenceReviewDTO;
import com.farmabook.farmAbook.shop.dto.ProductDecisionDTO;
import com.farmabook.farmAbook.shop.dto.ReportedProductDTO;
import com.farmabook.farmAbook.shop.dto.ShopPictureDTO;
import com.farmabook.farmAbook.shop.enums.LicenceStatus;
import com.farmabook.farmAbook.shop.service.ShopAdminService;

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
@RequestMapping("/api/shops/admin")
@PreAuthorize("hasRole('ADMIN')")
public class ShopAdminController {

    private final ShopAdminService adminService;

    public ShopAdminController(ShopAdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/licences")
    public ResponseEntity<ApiResponse<PageDTO<LicenceReviewDTO>>> getLicences(
            @RequestParam(defaultValue = "PENDING") LicenceStatus status, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Licences fetched successfully", adminService.getLicences(status, page));
    }

    @GetMapping("/licences/{licenceId}/document")
    public ResponseEntity<ApiResponse<ShopPictureDTO>> getDocument(@PathVariable UUID licenceId) {
        return ApiResponseUtil.success("Document fetched successfully", adminService.getDocument(licenceId));
    }

    @PostMapping("/licences/{licenceId}/decision")
    public ResponseEntity<ApiResponse<Void>> decide(
            @PathVariable UUID licenceId, @RequestBody @Valid LicenceDecisionDTO dto) {
        adminService.decide(licenceId, dto);
        return ApiResponseUtil.success("Decision saved", null);
    }

    /** Products that farmers reported, or those already removed. */
    @GetMapping("/products")
    public ResponseEntity<ApiResponse<PageDTO<ReportedProductDTO>>> getProducts(
            @RequestParam(defaultValue = "false") boolean removed, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Products fetched successfully", adminService.getProducts(removed, page));
    }

    @PostMapping("/products/{productId}/decision")
    public ResponseEntity<ApiResponse<Void>> decideProduct(
            @PathVariable UUID productId, @RequestBody @Valid ProductDecisionDTO dto) {
        adminService.decideProduct(productId, dto);
        return ApiResponseUtil.success("Decision saved", null);
    }
}
