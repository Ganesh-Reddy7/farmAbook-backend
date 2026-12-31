package com.farmabook.farmAbook.market.service;

import com.farmabook.farmAbook.booking.dto.BookingRequestDTO;
import com.farmabook.farmAbook.booking.entity.ServiceBooking;
import com.farmabook.farmAbook.booking.enums.BookingStatus;
import com.farmabook.farmAbook.booking.enums.ServiceEventType;
import com.farmabook.farmAbook.booking.repository.ServiceBookingRepository;
import com.farmabook.farmAbook.booking.service.BookingQueryService;
import com.farmabook.farmAbook.booking.service.BookingService;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.market.entity.MarketOrder;
import com.farmabook.farmAbook.market.entity.MarketOrderItem;
import com.farmabook.farmAbook.market.enums.NotificationType;
import com.farmabook.farmAbook.market.enums.OrderItemStatus;
import com.farmabook.farmAbook.market.enums.OrderStatus;
import com.farmabook.farmAbook.market.repository.MarketOrderRepository;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** A farmer who brings the crop to the buyer books a vehicle of the services for it. */
@Service
public class OrderTransportService {

    private final MarketOrderRepository orderRepository;
    private final ServiceBookingRepository bookingRepository;
    private final BookingService bookingService;
    private final BookingQueryService bookingQueryService;
    private final MarketNotificationService notifications;

    public OrderTransportService(MarketOrderRepository orderRepository, ServiceBookingRepository bookingRepository,
                                 BookingService bookingService, BookingQueryService bookingQueryService,
                                 MarketNotificationService notifications) {
        this.orderRepository = orderRepository;
        this.bookingRepository = bookingRepository;
        this.bookingService = bookingService;
        this.bookingQueryService = bookingQueryService;
        this.notifications = notifications;
    }

    /** One vehicle for everything the farmer sold in this order. Not before it is paid, as it can still be cancelled. */
    @Transactional
    public UUID book(UUID sellerId, UUID orderId, BookingRequestDTO dto) {
        MarketOrder order = orderRepository.lock(orderId).orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        if (!order.sellerIds().contains(sellerId)) throw new AccessDeniedException("This order belongs to someone else");
        List<MarketOrderItem> items = order.getItems().stream()
                .filter(i -> i.getSeller().getUserId().equals(sellerId) && i.getStatus() == OrderItemStatus.ACCEPTED).toList();
        if (order.getStatus() != OrderStatus.PAID || items.isEmpty()) {
            throw new BusinessRuleException("The order has already moved on. Please refresh");
        }
        if (items.stream().anyMatch(i -> i.hasTransport()
                || i.getTransport() != null && i.getTransport().getStatus() == BookingStatus.REQUESTED)) {
            throw new BusinessRuleException("Transport is already booked for this order");
        }
        if (dto.trip() == null) throw new BusinessRuleException("Please enter where the goods go");
        UUID bookingId = bookingService.book(sellerId, dto);
        ServiceBooking booking = bookingRepository.getReferenceById(bookingId);
        items.forEach(item -> item.setTransport(booking));
        return bookingId;
    }

    /** Tells the buyer when a driver agreed, and when that is over again. */
    void follow(ServiceBooking booking, ServiceEventType type) {
        boolean agreed = type == ServiceEventType.ACCEPTED;
        boolean ends = type == ServiceEventType.MOVED || type == ServiceEventType.CANCELLED || type == ServiceEventType.EXPIRED;
        if (booking.getTrip() == null || !agreed && !ends) return;
        for (MarketOrder order : orderRepository.findByTransport(booking.getId())) {
            boolean waiting = (order.getStatus() == OrderStatus.PAID || order.getStatus() == OrderStatus.PICKUP_SCHEDULED)
                    && order.getItems().stream().anyMatch(i -> i.getStatus() == OrderItemStatus.ACCEPTED
                            && i.getTransport() != null && i.getTransport().getId().equals(booking.getId()));
            // Of a request that nobody accepted the buyer never heard
            if (!waiting || ends && !bookingQueryService.wasAgreed(booking.getId())) continue;
            notifications.aboutOrder(order.getBuyer().getUserId(),
                    agreed ? NotificationType.TRANSPORT_BOOKED : NotificationType.TRANSPORT_CANCELLED,
                    order, booking.getFarmerName(), null);
        }
    }
}
