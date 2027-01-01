package com.farmabook.farmAbook.storage.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.storage.dto.ExtensionAnswerDTO;
import com.farmabook.farmAbook.storage.dto.ExtensionRequestDTO;
import com.farmabook.farmAbook.storage.dto.NewStorageNoticesDTO;
import com.farmabook.farmAbook.storage.dto.StorageBookingDTO;
import com.farmabook.farmAbook.storage.dto.StorageBookingDetailDTO;
import com.farmabook.farmAbook.storage.dto.StorageBookingRequestDTO;
import com.farmabook.farmAbook.storage.dto.StorageNoteDTO;
import com.farmabook.farmAbook.storage.dto.StorageNoticeDTO;
import com.farmabook.farmAbook.storage.dto.StorageRatingDTO;
import com.farmabook.farmAbook.storage.dto.StorageResultDTO;
import com.farmabook.farmAbook.storage.dto.StorageSummaryDTO;
import com.farmabook.farmAbook.storage.dto.StoreRequestDTO;
import com.farmabook.farmAbook.storage.dto.WithdrawRequestDTO;
import com.farmabook.farmAbook.storage.enums.StorageBookingStatus;
import com.farmabook.farmAbook.storage.enums.StorageSide;
import com.farmabook.farmAbook.storage.service.StorageBookingQueryService;
import com.farmabook.farmAbook.storage.service.StorageBookingService;
import com.farmabook.farmAbook.storage.service.StorageNotices;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Storing goods, for both sides. */
@RestController
@RequestMapping("/api/storage")
public class StorageBookingController {

    private final StorageBookingService bookingService;
    private final StorageBookingQueryService queryService;
    private final StorageNotices notices;

    public StorageBookingController(StorageBookingService bookingService, StorageBookingQueryService queryService,
                                    StorageNotices notices) {
        this.bookingService = bookingService;
        this.queryService = queryService;
        this.notices = notices;
    }

    /** Asks the owner. Answers with the id of the new booking. */
    @PostMapping("/{storageId}/bookings")
    public ResponseEntity<ApiResponse<UUID>> request(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID storageId,
            @RequestBody @Valid StorageBookingRequestDTO dto) {
        return ApiResponseUtil.success(HttpStatus.CREATED, "Request sent", bookingService.request(userId, storageId, dto));
    }

    @GetMapping("/bookings")
    public ResponseEntity<ApiResponse<PageDTO<StorageBookingDTO>>> getMine(
            @AuthenticationPrincipal UUID userId, @RequestParam StorageSide side,
            @RequestParam(required = false) List<StorageBookingStatus> status, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Bookings fetched successfully", queryService.getMine(userId, side, status, page));
    }

    @GetMapping("/bookings/{bookingId}")
    public ResponseEntity<ApiResponse<StorageBookingDetailDTO>> getOne(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID bookingId) {
        return ApiResponseUtil.success("Booking fetched successfully", queryService.getDetail(userId, bookingId));
    }

    @PostMapping("/bookings/{bookingId}/accept")
    public ResponseEntity<ApiResponse<Void>> accept(@AuthenticationPrincipal UUID userId, @PathVariable UUID bookingId) {
        bookingService.accept(userId, bookingId);
        return ApiResponseUtil.success("Request accepted", null);
    }

    @PostMapping("/bookings/{bookingId}/decline")
    public ResponseEntity<ApiResponse<Void>> decline(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID bookingId, @RequestBody @Valid StorageNoteDTO dto) {
        bookingService.decline(userId, bookingId, dto);
        return ApiResponseUtil.success("Request declined", null);
    }

    @PostMapping("/bookings/{bookingId}/cancel")
    public ResponseEntity<ApiResponse<Void>> cancel(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID bookingId, @RequestBody @Valid StorageNoteDTO dto) {
        bookingService.cancel(userId, bookingId, dto);
        return ApiResponseUtil.success("Booking cancelled", null);
    }

    /** The goods arrived and were weighed. */
    @PostMapping("/bookings/{bookingId}/store")
    public ResponseEntity<ApiResponse<Void>> store(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID bookingId, @RequestBody @Valid StoreRequestDTO dto) {
        bookingService.store(userId, bookingId, dto);
        return ApiResponseUtil.success("Goods stored", null);
    }

    @PostMapping("/bookings/{bookingId}/take-out")
    public ResponseEntity<ApiResponse<Void>> takeOut(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID bookingId, @RequestBody @Valid WithdrawRequestDTO dto) {
        bookingService.takeOut(userId, bookingId, dto);
        return ApiResponseUtil.success("Goods taken out", null);
    }

    /** The farmer asks to stay longer. */
    @PostMapping("/bookings/{bookingId}/longer")
    public ResponseEntity<ApiResponse<Void>> askLonger(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID bookingId, @RequestBody @Valid ExtensionRequestDTO dto) {
        bookingService.askLonger(userId, bookingId, dto);
        return ApiResponseUtil.success("Request sent", null);
    }

    @PostMapping("/bookings/{bookingId}/longer/answer")
    public ResponseEntity<ApiResponse<Void>> answerLonger(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID bookingId, @RequestBody @Valid ExtensionAnswerDTO dto) {
        bookingService.answerLonger(userId, bookingId, dto.accept());
        return ApiResponseUtil.success("Answer saved", null);
    }

    /** All goods were taken out. */
    @PostMapping("/bookings/{bookingId}/complete")
    public ResponseEntity<ApiResponse<Void>> complete(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID bookingId, @RequestBody @Valid StorageResultDTO dto) {
        bookingService.complete(userId, bookingId, dto);
        return ApiResponseUtil.success("Booking completed", null);
    }

    @PostMapping("/bookings/{bookingId}/paid")
    public ResponseEntity<ApiResponse<Void>> markPaid(@AuthenticationPrincipal UUID userId, @PathVariable UUID bookingId) {
        bookingService.markPaid(userId, bookingId);
        return ApiResponseUtil.success("Payment saved", null);
    }

    @PostMapping("/bookings/{bookingId}/rating")
    public ResponseEntity<ApiResponse<Void>> rate(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID bookingId, @RequestBody @Valid StorageRatingDTO dto) {
        bookingService.rate(userId, bookingId, dto);
        return ApiResponseUtil.success("Rating saved", null);
    }

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<StorageSummaryDTO>> getSummary(
            @AuthenticationPrincipal UUID userId, Authentication authentication) {
        boolean admin = authentication.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        return ApiResponseUtil.success("Summary fetched successfully", queryService.getSummary(userId, admin));
    }

    @GetMapping("/notices")
    public ResponseEntity<ApiResponse<PageDTO<StorageNoticeDTO>>> getNotices(
            @AuthenticationPrincipal UUID userId, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Notices fetched successfully", notices.getMine(userId, page));
    }

    @GetMapping("/notices/new")
    public ResponseEntity<ApiResponse<NewStorageNoticesDTO>> getNewNotices(
            @AuthenticationPrincipal UUID userId, @RequestParam(required = false) LocalDateTime since) {
        return ApiResponseUtil.success("Notices fetched successfully", notices.getNew(userId, since));
    }

    @PostMapping("/notices/read")
    public ResponseEntity<ApiResponse<Void>> markNoticesRead(@AuthenticationPrincipal UUID userId) {
        notices.markAllRead(userId);
        return ApiResponseUtil.success("Notices marked as read", null);
    }
}
