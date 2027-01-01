package com.farmabook.farmAbook.shop.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.shop.dto.EnquiryAnswerDTO;
import com.farmabook.farmAbook.shop.dto.EnquiryDTO;
import com.farmabook.farmAbook.shop.dto.EnquiryOrderDTO;
import com.farmabook.farmAbook.shop.dto.EnquiryRequestDTO;
import com.farmabook.farmAbook.shop.dto.HandedOverDTO;
import com.farmabook.farmAbook.shop.dto.OrderDTO;
import com.farmabook.farmAbook.shop.dto.OrderDetailDTO;
import com.farmabook.farmAbook.shop.dto.OrderRequestDTO;
import com.farmabook.farmAbook.shop.dto.ShopNoteDTO;
import com.farmabook.farmAbook.shop.dto.ShopRatingDTO;
import com.farmabook.farmAbook.shop.enums.EnquiryStatus;
import com.farmabook.farmAbook.shop.enums.OrderStatus;
import com.farmabook.farmAbook.shop.enums.ShopSide;
import com.farmabook.farmAbook.shop.service.ShopEnquiryService;
import com.farmabook.farmAbook.shop.service.ShopOrderQueryService;
import com.farmabook.farmAbook.shop.service.ShopOrderService;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Orders and enquiries, for both sides. */
@RestController
@RequestMapping("/api/shops")
public class ShopOrderController {

    private final ShopOrderService orderService;
    private final ShopOrderQueryService queryService;
    private final ShopEnquiryService enquiryService;

    public ShopOrderController(ShopOrderService orderService, ShopOrderQueryService queryService,
                               ShopEnquiryService enquiryService) {
        this.orderService = orderService;
        this.queryService = queryService;
        this.enquiryService = enquiryService;
    }

    /** Answers with the id of the new order. */
    @PostMapping("/{shopId}/orders")
    public ResponseEntity<ApiResponse<UUID>> order(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID shopId, @RequestBody @Valid OrderRequestDTO dto) {
        return ApiResponseUtil.success(HttpStatus.CREATED, "Order placed", orderService.order(userId, shopId, dto));
    }

    @GetMapping("/orders")
    public ResponseEntity<ApiResponse<PageDTO<OrderDTO>>> getMine(
            @AuthenticationPrincipal UUID userId, @RequestParam ShopSide side,
            @RequestParam(required = false) List<OrderStatus> status, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Orders fetched successfully", queryService.getMine(userId, side, status, page));
    }

    @GetMapping("/orders/{orderId}")
    public ResponseEntity<ApiResponse<OrderDetailDTO>> getOne(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID orderId) {
        return ApiResponseUtil.success("Order fetched successfully", queryService.getDetail(userId, orderId));
    }

    @PostMapping("/orders/{orderId}/accept")
    public ResponseEntity<ApiResponse<Void>> accept(@AuthenticationPrincipal UUID userId, @PathVariable UUID orderId) {
        orderService.accept(userId, orderId);
        return ApiResponseUtil.success("Order accepted", null);
    }

    @PostMapping("/orders/{orderId}/decline")
    public ResponseEntity<ApiResponse<Void>> decline(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID orderId, @RequestBody @Valid ShopNoteDTO dto) {
        orderService.decline(userId, orderId, dto);
        return ApiResponseUtil.success("Order declined", null);
    }

    /** It can be collected, or it is on the way. */
    @PostMapping("/orders/{orderId}/ready")
    public ResponseEntity<ApiResponse<Void>> ready(@AuthenticationPrincipal UUID userId, @PathVariable UUID orderId) {
        orderService.ready(userId, orderId);
        return ApiResponseUtil.success("Order is ready", null);
    }

    @PostMapping("/orders/{orderId}/complete")
    public ResponseEntity<ApiResponse<Void>> complete(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID orderId, @RequestBody @Valid HandedOverDTO dto) {
        orderService.complete(userId, orderId, dto.paid());
        return ApiResponseUtil.success("Order completed", null);
    }

    @PostMapping("/orders/{orderId}/paid")
    public ResponseEntity<ApiResponse<Void>> markPaid(@AuthenticationPrincipal UUID userId, @PathVariable UUID orderId) {
        orderService.markPaid(userId, orderId);
        return ApiResponseUtil.success("Payment saved", null);
    }

    @PostMapping("/orders/{orderId}/cancel")
    public ResponseEntity<ApiResponse<Void>> cancel(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID orderId, @RequestBody @Valid ShopNoteDTO dto) {
        orderService.cancel(userId, orderId, dto);
        return ApiResponseUtil.success("Order cancelled", null);
    }

    @PostMapping("/orders/{orderId}/rating")
    public ResponseEntity<ApiResponse<Void>> rate(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID orderId, @RequestBody @Valid ShopRatingDTO dto) {
        orderService.rate(userId, orderId, dto);
        return ApiResponseUtil.success("Rating saved", null);
    }

    /** Asks for the price of a machine. Answers with the id of the new enquiry. */
    @PostMapping("/products/{productId}/enquiries")
    public ResponseEntity<ApiResponse<UUID>> ask(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID productId, @RequestBody @Valid EnquiryRequestDTO dto) {
        return ApiResponseUtil.success(HttpStatus.CREATED, "Enquiry sent", enquiryService.ask(userId, productId, dto));
    }

    @GetMapping("/enquiries")
    public ResponseEntity<ApiResponse<PageDTO<EnquiryDTO>>> getEnquiries(
            @AuthenticationPrincipal UUID userId, @RequestParam ShopSide side,
            @RequestParam(required = false) List<EnquiryStatus> status, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Enquiries fetched successfully",
                enquiryService.getMine(userId, side, status, page));
    }

    @GetMapping("/enquiries/{enquiryId}")
    public ResponseEntity<ApiResponse<EnquiryDTO>> getEnquiry(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID enquiryId) {
        return ApiResponseUtil.success("Enquiry fetched successfully", enquiryService.getOne(userId, enquiryId));
    }

    @PostMapping("/enquiries/{enquiryId}/answer")
    public ResponseEntity<ApiResponse<Void>> answer(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID enquiryId, @RequestBody @Valid EnquiryAnswerDTO dto) {
        enquiryService.answer(userId, enquiryId, dto);
        return ApiResponseUtil.success("Answer sent", null);
    }

    /** Orders at the answered price. Answers with the id of the new order. */
    @PostMapping("/enquiries/{enquiryId}/order")
    public ResponseEntity<ApiResponse<UUID>> orderAnswered(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID enquiryId, @RequestBody @Valid EnquiryOrderDTO dto) {
        return ApiResponseUtil.success(HttpStatus.CREATED, "Order placed", enquiryService.order(userId, enquiryId, dto));
    }

    @PostMapping("/enquiries/{enquiryId}/close")
    public ResponseEntity<ApiResponse<Void>> close(@AuthenticationPrincipal UUID userId, @PathVariable UUID enquiryId) {
        enquiryService.close(userId, enquiryId);
        return ApiResponseUtil.success("Enquiry closed", null);
    }
}
