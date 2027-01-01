package com.farmabook.farmAbook.shop.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.shop.dto.LicenceRequestDTO;
import com.farmabook.farmAbook.shop.dto.MyShopDTO;
import com.farmabook.farmAbook.shop.dto.NewShopNoticesDTO;
import com.farmabook.farmAbook.shop.dto.ShopCardDTO;
import com.farmabook.farmAbook.shop.dto.ShopCategoryDTO;
import com.farmabook.farmAbook.shop.dto.ShopDetailDTO;
import com.farmabook.farmAbook.shop.dto.ShopNoticeDTO;
import com.farmabook.farmAbook.shop.dto.ShopOpenDTO;
import com.farmabook.farmAbook.shop.dto.ShopRequestDTO;
import com.farmabook.farmAbook.shop.dto.ShopSummaryDTO;
import com.farmabook.farmAbook.shop.service.ShopNotices;
import com.farmabook.farmAbook.shop.service.ShopOrderQueryService;
import com.farmabook.farmAbook.shop.service.ShopService;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Agri shops: finding them and their products, and keeping an own one. */
@RestController
@RequestMapping("/api/shops")
public class ShopController {

    private static final int WIDEST = 500;

    private final ShopService shopService;
    private final ShopOrderQueryService queryService;
    private final ShopNotices notices;

    public ShopController(ShopService shopService, ShopOrderQueryService queryService, ShopNotices notices) {
        this.shopService = shopService;
        this.queryService = queryService;
        this.notices = notices;
    }

    @GetMapping("/categories")
    public ResponseEntity<ApiResponse<List<ShopCategoryDTO>>> getCategories() {
        return ApiResponseUtil.success("Categories fetched successfully", shopService.getCategories());
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageDTO<ShopCardDTO>>> search(
            @RequestParam String pincode, @RequestParam(defaultValue = "50") int radius,
            @RequestParam(required = false) String category, @RequestParam(required = false) String text,
            @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Shops fetched successfully",
                shopService.search(pincode, Math.min(radius, WIDEST), category, text, page));
    }

    @GetMapping("/{shopId}")
    public ResponseEntity<ApiResponse<ShopDetailDTO>> getOne(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID shopId,
            @RequestParam(required = false) String pincode) {
        return ApiResponseUtil.success("Shop fetched successfully", shopService.getDetail(userId, shopId, pincode));
    }

    @GetMapping("/mine")
    public ResponseEntity<ApiResponse<MyShopDTO>> getMine(@AuthenticationPrincipal UUID userId) {
        return ApiResponseUtil.success("Shop fetched successfully", shopService.getMine(userId));
    }

    @PutMapping("/mine")
    public ResponseEntity<ApiResponse<Void>> saveMine(
            @AuthenticationPrincipal UUID userId, @RequestBody @Valid ShopRequestDTO dto) {
        shopService.saveMine(userId, dto);
        return ApiResponseUtil.success("Shop saved", null);
    }

    @PostMapping("/mine/open")
    public ResponseEntity<ApiResponse<Void>> setOpen(
            @AuthenticationPrincipal UUID userId, @RequestBody @Valid ShopOpenDTO dto) {
        shopService.setOpen(userId, dto.open());
        return ApiResponseUtil.success("Shop saved", null);
    }

    /** Sends a new or renewed licence to the admins. */
    @PutMapping("/mine/licences/{typeCode}")
    public ResponseEntity<ApiResponse<Void>> sendLicence(
            @AuthenticationPrincipal UUID userId, @PathVariable String typeCode, @RequestBody @Valid LicenceRequestDTO dto) {
        shopService.sendLicence(userId, typeCode, dto);
        return ApiResponseUtil.success("Licence sent", null);
    }

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<ShopSummaryDTO>> getSummary(
            @AuthenticationPrincipal UUID userId, Authentication authentication) {
        boolean admin = authentication.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        return ApiResponseUtil.success("Summary fetched successfully", queryService.getSummary(userId, admin));
    }

    @GetMapping("/notices")
    public ResponseEntity<ApiResponse<PageDTO<ShopNoticeDTO>>> getNotices(
            @AuthenticationPrincipal UUID userId, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Notices fetched successfully", notices.getMine(userId, page));
    }

    @GetMapping("/notices/new")
    public ResponseEntity<ApiResponse<NewShopNoticesDTO>> getNewNotices(
            @AuthenticationPrincipal UUID userId, @RequestParam(required = false) LocalDateTime since) {
        return ApiResponseUtil.success("Notices fetched successfully", notices.getNew(userId, since));
    }

    @PostMapping("/notices/read")
    public ResponseEntity<ApiResponse<Void>> markNoticesRead(@AuthenticationPrincipal UUID userId) {
        notices.markAllRead(userId);
        return ApiResponseUtil.success("Notices marked as read", null);
    }
}
