package com.farmabook.farmAbook.market.controller;

import com.farmabook.farmAbook.booking.dto.BookingRequestDTO;
import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.market.dto.DisputeRequestDTO;
import com.farmabook.farmAbook.market.dto.OrderDetailDTO;
import com.farmabook.farmAbook.market.dto.OrderOfBookingDTO;
import com.farmabook.farmAbook.market.dto.OrderRequestDTO;
import com.farmabook.farmAbook.market.dto.OrderSummaryDTO;
import com.farmabook.farmAbook.market.dto.PageDTO;
import com.farmabook.farmAbook.market.dto.PaymentRequestDTO;
import com.farmabook.farmAbook.market.dto.QuoteDTO;
import com.farmabook.farmAbook.market.dto.QuoteRequestDTO;
import com.farmabook.farmAbook.market.dto.RatingRequestDTO;
import com.farmabook.farmAbook.market.dto.ShipmentRequestDTO;
import com.farmabook.farmAbook.market.enums.OrderStatus;
import com.farmabook.farmAbook.market.enums.TradeSide;
import com.farmabook.farmAbook.market.service.OrderFlowService;
import com.farmabook.farmAbook.market.service.OrderPlacementService;
import com.farmabook.farmAbook.market.service.OrderQueryService;
import com.farmabook.farmAbook.market.service.OrderTransportService;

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

import java.util.UUID;
import java.util.List;

@RestController
@RequestMapping("/api/market/orders")
public class OrderController {

    private final OrderPlacementService placementService;
    private final OrderFlowService flowService;
    private final OrderQueryService queryService;
    private final OrderTransportService transportService;

    public OrderController(OrderPlacementService placementService, OrderFlowService flowService,
                           OrderQueryService queryService,
                           OrderTransportService transportService) {
        this.placementService = placementService;
        this.flowService = flowService;
        this.queryService = queryService;
        this.transportService = transportService;
    }

    /** Who could deliver this quantity, and for how much. */
    @PostMapping("/quote")
    public ResponseEntity<ApiResponse<QuoteDTO>> quote(
            @AuthenticationPrincipal UUID userId, @RequestBody @Valid QuoteRequestDTO dto) {
        return ApiResponseUtil.success("Quote calculated", placementService.quote(userId, dto));
    }

    /** Answers with the id of the new order. */
    @PostMapping
    public ResponseEntity<ApiResponse<UUID>> place(
            @AuthenticationPrincipal UUID userId, @RequestBody @Valid OrderRequestDTO dto) {
        return ApiResponseUtil.success(HttpStatus.CREATED, "Order placed", placementService.place(userId, dto));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageDTO<OrderSummaryDTO>>> getMine(
            @AuthenticationPrincipal UUID userId, @RequestParam TradeSide side,
            @RequestParam(required = false) List<OrderStatus> status, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Orders fetched successfully", queryService.getMine(userId, side, status, page));
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<ApiResponse<OrderDetailDTO>> getDetail(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID orderId) {
        return ApiResponseUtil.success("Order fetched successfully", queryService.getDetail(userId, orderId));
    }

    @PostMapping("/{orderId}/items/{itemId}/accept")
    public ResponseEntity<ApiResponse<Void>> accept(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID orderId, @PathVariable UUID itemId) {
        flowService.answerItem(userId, orderId, itemId, true);
        return ApiResponseUtil.success("Order accepted", null);
    }

    @PostMapping("/{orderId}/items/{itemId}/decline")
    public ResponseEntity<ApiResponse<Void>> decline(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID orderId, @PathVariable UUID itemId) {
        flowService.answerItem(userId, orderId, itemId, false);
        return ApiResponseUtil.success("Order declined", null);
    }

    @PostMapping("/{orderId}/cancel")
    public ResponseEntity<ApiResponse<Void>> cancel(@AuthenticationPrincipal UUID userId, @PathVariable UUID orderId) {
        flowService.cancel(userId, orderId);
        return ApiResponseUtil.success("Order cancelled", null);
    }

    @PostMapping("/{orderId}/payment")
    public ResponseEntity<ApiResponse<Void>> submitPayment(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID orderId, @RequestBody @Valid PaymentRequestDTO dto) {
        flowService.submitPayment(userId, orderId, dto.reference());
        return ApiResponseUtil.success("Payment sent for checking", null);
    }

    @PostMapping("/{orderId}/schedule-pickup")
    public ResponseEntity<ApiResponse<Void>> schedulePickup(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID orderId, @RequestBody @Valid ShipmentRequestDTO dto) {
        flowService.schedulePickup(userId, orderId, dto);
        return ApiResponseUtil.success("Pickup scheduled", null);
    }

    /** The farmer books a vehicle that takes the own part of the order to the buyer. */
    @PostMapping("/{orderId}/transport")
    public ResponseEntity<ApiResponse<UUID>> bookTransport(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID orderId, @RequestBody @Valid BookingRequestDTO dto) {
        return ApiResponseUtil.success(HttpStatus.CREATED, "Request sent", transportService.book(userId, orderId, dto));
    }

    /** The order a booking of the user belongs to, or nothing. */
    @GetMapping("/of-booking/{bookingId}")
    public ResponseEntity<ApiResponse<OrderOfBookingDTO>> getOfBooking(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID bookingId) {
        return ApiResponseUtil.success("Order fetched successfully", queryService.getOfBooking(userId, bookingId));
    }

    @PostMapping("/{orderId}/items/{itemId}/hand-over")
    public ResponseEntity<ApiResponse<Void>> handOver(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID orderId, @PathVariable UUID itemId) {
        flowService.handOver(userId, orderId, itemId);
        return ApiResponseUtil.success("Crop handed over", null);
    }

    @PostMapping("/{orderId}/delivered")
    public ResponseEntity<ApiResponse<Void>> confirmDelivery(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID orderId) {
        flowService.confirmDelivery(userId, orderId);
        return ApiResponseUtil.success("Delivery confirmed", null);
    }

    @PostMapping("/{orderId}/dispute")
    public ResponseEntity<ApiResponse<Void>> openDispute(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID orderId, @RequestBody @Valid DisputeRequestDTO dto) {
        flowService.openDispute(userId, orderId, dto);
        return ApiResponseUtil.success("Problem reported", null);
    }

    @PostMapping("/{orderId}/items/{itemId}/rating")
    public ResponseEntity<ApiResponse<Void>> rate(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID orderId, @PathVariable UUID itemId,
            @RequestBody @Valid RatingRequestDTO dto) {
        flowService.rate(userId, orderId, itemId, dto);
        return ApiResponseUtil.success("Thank you for the rating", null);
    }
}
