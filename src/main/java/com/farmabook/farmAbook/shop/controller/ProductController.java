package com.farmabook.farmAbook.shop.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.shop.dto.ProductCardDTO;
import com.farmabook.farmAbook.shop.dto.ProductDetailDTO;
import com.farmabook.farmAbook.shop.dto.ProductRequestDTO;
import com.farmabook.farmAbook.shop.dto.ProductStatusDTO;
import com.farmabook.farmAbook.shop.dto.ShopPictureDTO;
import com.farmabook.farmAbook.shop.dto.ShopReportDTO;
import com.farmabook.farmAbook.shop.dto.StockDTO;
import com.farmabook.farmAbook.shop.enums.ProductSort;
import com.farmabook.farmAbook.shop.service.ProductService;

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

import java.util.UUID;

@RestController
@RequestMapping("/api/shops/products")
public class ProductController {

    private static final int WIDEST = 500;

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    /** With a shop only its products, also sold out ones. */
    @GetMapping
    public ResponseEntity<ApiResponse<PageDTO<ProductCardDTO>>> search(
            @RequestParam String pincode, @RequestParam(defaultValue = "50") int radius,
            @RequestParam(required = false) UUID shop, @RequestParam(required = false) String category,
            @RequestParam(required = false) String text, @RequestParam(defaultValue = "false") boolean delivered,
            @RequestParam(defaultValue = "NEAREST") ProductSort sort, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Products fetched successfully", productService.search(
                pincode, Math.min(radius, WIDEST), shop, category, text, delivered, sort, page));
    }

    @GetMapping("/mine")
    public ResponseEntity<ApiResponse<PageDTO<ProductCardDTO>>> getMine(
            @AuthenticationPrincipal UUID userId, @RequestParam(required = false) String category,
            @RequestParam(required = false) String text, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Products fetched successfully",
                productService.getMine(userId, category, text, page));
    }

    @GetMapping("/{productId}")
    public ResponseEntity<ApiResponse<ProductDetailDTO>> getOne(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID productId,
            @RequestParam(required = false) String pincode) {
        return ApiResponseUtil.success("Product fetched successfully",
                productService.getDetail(userId, productId, pincode));
    }

    /** Answers with the id of the new product. */
    @PostMapping
    public ResponseEntity<ApiResponse<UUID>> create(
            @AuthenticationPrincipal UUID userId, @RequestBody @Valid ProductRequestDTO dto) {
        return ApiResponseUtil.success(HttpStatus.CREATED, "Product added", productService.create(userId, dto));
    }

    @PutMapping("/{productId}")
    public ResponseEntity<ApiResponse<Void>> update(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID productId, @RequestBody @Valid ProductRequestDTO dto) {
        productService.update(userId, productId, dto);
        return ApiResponseUtil.success("Product saved", null);
    }

    @PostMapping("/{productId}/stock")
    public ResponseEntity<ApiResponse<Void>> setStock(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID productId, @RequestBody @Valid StockDTO dto) {
        productService.setStock(userId, productId, dto.stock());
        return ApiResponseUtil.success("Stock saved", null);
    }

    @PostMapping("/{productId}/status")
    public ResponseEntity<ApiResponse<Void>> setStatus(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID productId, @RequestBody @Valid ProductStatusDTO dto) {
        productService.setStatus(userId, productId, dto.status());
        return ApiResponseUtil.success("Product saved", null);
    }

    @PostMapping("/{productId}/photos")
    public ResponseEntity<ApiResponse<UUID>> addPhoto(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID productId, @RequestBody @Valid ShopPictureDTO dto) {
        return ApiResponseUtil.success(HttpStatus.CREATED, "Photo added", productService.addPhoto(userId, productId, dto));
    }

    @DeleteMapping("/{productId}/photos/{photoId}")
    public ResponseEntity<ApiResponse<Void>> deletePhoto(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID productId, @PathVariable UUID photoId) {
        productService.deletePhoto(userId, productId, photoId);
        return ApiResponseUtil.success("Photo deleted", null);
    }

    @GetMapping("/photos/{photoId}")
    public ResponseEntity<ApiResponse<ShopPictureDTO>> getPhoto(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID photoId, Authentication authentication) {
        return ApiResponseUtil.success("Photo fetched successfully", productService.getPhoto(userId, photoId,
                authentication.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"))));
    }

    @PostMapping("/{productId}/reports")
    public ResponseEntity<ApiResponse<Void>> report(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID productId, @RequestBody @Valid ShopReportDTO dto) {
        productService.report(userId, productId, dto);
        return ApiResponseUtil.success("Thank you, an admin will look at it", null);
    }
}
