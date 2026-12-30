package com.farmabook.farmAbook.booking.controller;

import com.farmabook.farmAbook.booking.dto.DaySlotsDTO;
import com.farmabook.farmAbook.booking.dto.NewNoticesDTO;
import com.farmabook.farmAbook.booking.dto.OfferingDTO;
import com.farmabook.farmAbook.booking.dto.PageDTO;
import com.farmabook.farmAbook.booking.dto.ProviderCardDTO;
import com.farmabook.farmAbook.booking.dto.ServiceNoticeDTO;
import com.farmabook.farmAbook.booking.dto.ServiceSummaryDTO;
import com.farmabook.farmAbook.booking.dto.ServiceTypeDTO;
import com.farmabook.farmAbook.booking.enums.ProviderSort;
import com.farmabook.farmAbook.booking.service.BookingQueryService;
import com.farmabook.farmAbook.booking.service.ServiceCatalog;
import com.farmabook.farmAbook.booking.service.ServiceNotices;
import com.farmabook.farmAbook.booking.service.ServiceSearch;
import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** What exists, who offers it nearby and when they have time. */
@RestController
@RequestMapping("/api/services")
public class ServiceController {

    private final ServiceCatalog catalog;
    private final ServiceSearch search;
    private final BookingQueryService queryService;
    private final ServiceNotices notices;

    public ServiceController(ServiceCatalog catalog, ServiceSearch search, BookingQueryService queryService,
                             ServiceNotices notices) {
        this.catalog = catalog;
        this.search = search;
        this.queryService = queryService;
        this.notices = notices;
    }

    @GetMapping("/types")
    public ResponseEntity<ApiResponse<List<ServiceTypeDTO>>> getTypes() {
        return ApiResponseUtil.success("Services fetched successfully", catalog.getTypes());
    }

    @GetMapping("/providers")
    public ResponseEntity<ApiResponse<PageDTO<ProviderCardDTO>>> findProviders(
            @RequestParam String type, @RequestParam String pincode, @RequestParam(required = false) String work,
            @RequestParam(required = false) LocalDate day, @RequestParam(defaultValue = "NEAREST") ProviderSort sort,
            @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Providers fetched successfully",
                search.findProviders(type, work, pincode, day, sort, page));
    }

    @GetMapping("/offerings/{offeringId}")
    public ResponseEntity<ApiResponse<OfferingDTO>> getOffering(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID offeringId,
            @RequestParam(required = false) String pincode) {
        return ApiResponseUtil.success("Service fetched successfully", search.getOffering(userId, offeringId, pincode));
    }

    /** All days that can be booked, with free and taken times. */
    @GetMapping("/offerings/{offeringId}/slots")
    public ResponseEntity<ApiResponse<List<DaySlotsDTO>>> getSlots(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID offeringId) {
        return ApiResponseUtil.success("Times fetched successfully", search.getSlots(userId, offeringId));
    }

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<ServiceSummaryDTO>> getSummary(
            @AuthenticationPrincipal UUID userId, HttpServletRequest request) {
        return ApiResponseUtil.success("Summary fetched successfully",
                queryService.getSummary(userId, request.isUserInRole("ADMIN")));
    }

    @GetMapping("/notices")
    public ResponseEntity<ApiResponse<PageDTO<ServiceNoticeDTO>>> getNotices(
            @AuthenticationPrincipal UUID userId, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Notices fetched successfully", notices.getMine(userId, page));
    }

    @PostMapping("/notices/read")
    public ResponseEntity<ApiResponse<Void>> markNoticesRead(@AuthenticationPrincipal UUID userId) {
        notices.markAllRead(userId);
        return ApiResponseUtil.success("Notices marked as read", null);
    }

    /** Phones ask in the background. Without since they only get the time to begin with. */
    @GetMapping("/notices/new")
    public ResponseEntity<ApiResponse<NewNoticesDTO>> getNewNotices(
            @AuthenticationPrincipal UUID userId, @RequestParam(required = false) LocalDateTime since) {
        return ApiResponseUtil.success("Notices fetched successfully", notices.getNew(userId, since));
    }
}
