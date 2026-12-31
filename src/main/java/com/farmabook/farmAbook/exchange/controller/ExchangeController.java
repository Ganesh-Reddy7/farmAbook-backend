package com.farmabook.farmAbook.exchange.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.exchange.dto.ExchangeNoticeDTO;
import com.farmabook.farmAbook.exchange.dto.ExchangeSummaryDTO;
import com.farmabook.farmAbook.exchange.dto.FreeDayDTO;
import com.farmabook.farmAbook.exchange.dto.ItemDTO;
import com.farmabook.farmAbook.exchange.dto.ItemDetailDTO;
import com.farmabook.farmAbook.exchange.dto.ItemRequestDTO;
import com.farmabook.farmAbook.exchange.dto.ItemStatusRequestDTO;
import com.farmabook.farmAbook.exchange.dto.KindDTO;
import com.farmabook.farmAbook.exchange.dto.NewExchangeNoticesDTO;
import com.farmabook.farmAbook.exchange.dto.PhotoDataDTO;
import com.farmabook.farmAbook.exchange.dto.ReportRequestDTO;
import com.farmabook.farmAbook.exchange.enums.DealType;
import com.farmabook.farmAbook.exchange.enums.ItemSort;
import com.farmabook.farmAbook.exchange.enums.ItemStatus;
import com.farmabook.farmAbook.exchange.service.DealQueryService;
import com.farmabook.farmAbook.exchange.service.ExchangeNotices;
import com.farmabook.farmAbook.exchange.service.ItemService;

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

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Rent & Buy: what farmers offer to each other. */
@RestController
@RequestMapping("/api/exchange")
public class ExchangeController {

    private static final int WIDEST = 500;

    private final ItemService itemService;
    private final DealQueryService dealQueryService;
    private final ExchangeNotices notices;

    public ExchangeController(ItemService itemService, DealQueryService dealQueryService, ExchangeNotices notices) {
        this.itemService = itemService;
        this.dealQueryService = dealQueryService;
        this.notices = notices;
    }

    @GetMapping("/kinds")
    public ResponseEntity<ApiResponse<List<KindDTO>>> getKinds() {
        return ApiResponseUtil.success("Kinds fetched successfully", itemService.getKinds());
    }

    @GetMapping("/items")
    public ResponseEntity<ApiResponse<PageDTO<ItemDTO>>> search(
            @AuthenticationPrincipal UUID userId, @RequestParam String pincode,
            @RequestParam(defaultValue = "50") int radius, @RequestParam(required = false) String kind,
            @RequestParam(required = false) DealType type, @RequestParam(required = false) String text,
            @RequestParam(defaultValue = "NEAREST") ItemSort sort, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Items fetched successfully", itemService.search(
                userId, pincode, Math.min(radius, WIDEST), kind, type, text, sort, page));
    }

    @GetMapping("/items/mine")
    public ResponseEntity<ApiResponse<PageDTO<ItemDTO>>> getMine(
            @AuthenticationPrincipal UUID userId, @RequestParam(required = false) List<ItemStatus> status,
            @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Items fetched successfully", itemService.getMine(userId, status, page));
    }

    @GetMapping("/items/{itemId}")
    public ResponseEntity<ApiResponse<ItemDetailDTO>> getOne(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID itemId,
            @RequestParam(required = false) String pincode) {
        return ApiResponseUtil.success("Item fetched successfully", itemService.getDetail(userId, itemId, pincode));
    }

    /** How many pieces can be rented on each of the next days. */
    @GetMapping("/items/{itemId}/days")
    public ResponseEntity<ApiResponse<List<FreeDayDTO>>> getFreeDays(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID itemId) {
        return ApiResponseUtil.success("Days fetched successfully", itemService.getFreeDays(userId, itemId));
    }

    /** Answers with the id of the new item. */
    @PostMapping("/items")
    public ResponseEntity<ApiResponse<UUID>> create(
            @AuthenticationPrincipal UUID userId, @RequestBody @Valid ItemRequestDTO dto) {
        return ApiResponseUtil.success(HttpStatus.CREATED, "Item added", itemService.create(userId, dto));
    }

    @PutMapping("/items/{itemId}")
    public ResponseEntity<ApiResponse<Void>> update(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID itemId, @RequestBody @Valid ItemRequestDTO dto) {
        itemService.update(userId, itemId, dto);
        return ApiResponseUtil.success("Item saved", null);
    }

    @PostMapping("/items/{itemId}/status")
    public ResponseEntity<ApiResponse<Void>> setStatus(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID itemId, @RequestBody @Valid ItemStatusRequestDTO dto) {
        itemService.setStatus(userId, itemId, dto.status());
        return ApiResponseUtil.success("Item saved", null);
    }

    @PostMapping("/items/{itemId}/photos")
    public ResponseEntity<ApiResponse<UUID>> addPhoto(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID itemId, @RequestBody @Valid PhotoDataDTO dto) {
        return ApiResponseUtil.success(HttpStatus.CREATED, "Photo added", itemService.addPhoto(userId, itemId, dto));
    }

    @DeleteMapping("/items/{itemId}/photos/{photoId}")
    public ResponseEntity<ApiResponse<Void>> deletePhoto(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID itemId, @PathVariable UUID photoId) {
        itemService.deletePhoto(userId, itemId, photoId);
        return ApiResponseUtil.success("Photo deleted", null);
    }

    @GetMapping("/photos/{photoId}")
    public ResponseEntity<ApiResponse<PhotoDataDTO>> getPhoto(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID photoId) {
        return ApiResponseUtil.success("Photo fetched successfully", itemService.getPhoto(userId, photoId));
    }

    @PostMapping("/items/{itemId}/report")
    public ResponseEntity<ApiResponse<Void>> report(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID itemId, @RequestBody @Valid ReportRequestDTO dto) {
        itemService.report(userId, itemId, dto);
        return ApiResponseUtil.success("Report saved", null);
    }

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<ExchangeSummaryDTO>> getSummary(
            @AuthenticationPrincipal UUID userId, Authentication authentication) {
        boolean admin = authentication.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        return ApiResponseUtil.success("Summary fetched successfully", dealQueryService.getSummary(userId, admin));
    }

    @GetMapping("/notices")
    public ResponseEntity<ApiResponse<PageDTO<ExchangeNoticeDTO>>> getNotices(
            @AuthenticationPrincipal UUID userId, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Notices fetched successfully", notices.getMine(userId, page));
    }

    @GetMapping("/notices/new")
    public ResponseEntity<ApiResponse<NewExchangeNoticesDTO>> getNewNotices(
            @AuthenticationPrincipal UUID userId, @RequestParam(required = false) LocalDateTime since) {
        return ApiResponseUtil.success("Notices fetched successfully", notices.getNew(userId, since));
    }

    @PostMapping("/notices/read")
    public ResponseEntity<ApiResponse<Void>> markNoticesRead(@AuthenticationPrincipal UUID userId) {
        notices.markAllRead(userId);
        return ApiResponseUtil.success("Notices marked as read", null);
    }
}
