package com.farmabook.farmAbook.booking.controller;

import com.farmabook.farmAbook.booking.dto.BookingDTO;
import com.farmabook.farmAbook.booking.dto.BookingDetailDTO;
import com.farmabook.farmAbook.booking.dto.BookingMoveDTO;
import com.farmabook.farmAbook.booking.dto.BookingRatingDTO;
import com.farmabook.farmAbook.booking.dto.BookingReasonDTO;
import com.farmabook.farmAbook.booking.dto.BookingRequestDTO;
import com.farmabook.farmAbook.booking.dto.BookingResultDTO;
import com.farmabook.farmAbook.booking.dto.PageDTO;
import com.farmabook.farmAbook.booking.enums.BookingSide;
import com.farmabook.farmAbook.booking.enums.BookingStatus;
import com.farmabook.farmAbook.booking.service.BookingQueryService;
import com.farmabook.farmAbook.booking.service.BookingService;
import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;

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

/** Bookings of a service, for the farmer and for the provider. */
@RestController
@RequestMapping("/api/services/bookings")
public class BookingController {

    private final BookingService bookingService;
    private final BookingQueryService queryService;

    public BookingController(BookingService bookingService, BookingQueryService queryService) {
        this.bookingService = bookingService;
        this.queryService = queryService;
    }

    /** Answers with the id of the new booking. */
    @PostMapping
    public ResponseEntity<ApiResponse<UUID>> book(
            @AuthenticationPrincipal UUID userId, @RequestBody @Valid BookingRequestDTO dto) {
        return ApiResponseUtil.success(HttpStatus.CREATED, "Booking requested", bookingService.book(userId, dto));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageDTO<BookingDTO>>> getMine(
            @AuthenticationPrincipal UUID userId, @RequestParam BookingSide side,
            @RequestParam(required = false) List<BookingStatus> status, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Bookings fetched successfully", queryService.getMine(userId, side, status, page));
    }

    @GetMapping("/{bookingId}")
    public ResponseEntity<ApiResponse<BookingDetailDTO>> getOne(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID bookingId) {
        return ApiResponseUtil.success("Booking fetched successfully", queryService.getDetail(userId, bookingId));
    }

    @PostMapping("/{bookingId}/accept")
    public ResponseEntity<ApiResponse<Void>> accept(@AuthenticationPrincipal UUID userId, @PathVariable UUID bookingId) {
        bookingService.accept(userId, bookingId);
        return ApiResponseUtil.success("Booking accepted", null);
    }

    @PostMapping("/{bookingId}/decline")
    public ResponseEntity<ApiResponse<Void>> decline(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID bookingId, @RequestBody @Valid BookingReasonDTO dto) {
        bookingService.decline(userId, bookingId, dto);
        return ApiResponseUtil.success("Booking declined", null);
    }

    @PostMapping("/{bookingId}/cancel")
    public ResponseEntity<ApiResponse<Void>> cancel(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID bookingId, @RequestBody @Valid BookingReasonDTO dto) {
        bookingService.cancel(userId, bookingId, dto);
        return ApiResponseUtil.success("Booking cancelled", null);
    }

    @PostMapping("/{bookingId}/move")
    public ResponseEntity<ApiResponse<Void>> move(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID bookingId, @RequestBody @Valid BookingMoveDTO dto) {
        bookingService.move(userId, bookingId, dto);
        return ApiResponseUtil.success("Booking moved", null);
    }

    @PostMapping("/{bookingId}/start")
    public ResponseEntity<ApiResponse<Void>> start(@AuthenticationPrincipal UUID userId, @PathVariable UUID bookingId) {
        bookingService.start(userId, bookingId);
        return ApiResponseUtil.success("Work started", null);
    }

    @PostMapping("/{bookingId}/complete")
    public ResponseEntity<ApiResponse<Void>> complete(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID bookingId, @RequestBody @Valid BookingResultDTO dto) {
        bookingService.complete(userId, bookingId, dto);
        return ApiResponseUtil.success("Work completed", null);
    }

    @PostMapping("/{bookingId}/paid")
    public ResponseEntity<ApiResponse<Void>> markPaid(@AuthenticationPrincipal UUID userId, @PathVariable UUID bookingId) {
        bookingService.markPaid(userId, bookingId);
        return ApiResponseUtil.success("Payment saved", null);
    }

    @PostMapping("/{bookingId}/rating")
    public ResponseEntity<ApiResponse<Void>> rate(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID bookingId, @RequestBody @Valid BookingRatingDTO dto) {
        bookingService.rate(userId, bookingId, dto);
        return ApiResponseUtil.success("Rating saved", null);
    }
}
