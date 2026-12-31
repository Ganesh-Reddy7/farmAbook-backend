package com.farmabook.farmAbook.market.service;

import com.farmabook.farmAbook.booking.event.BookingChangedEvent;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Hears of every step of a booking, within its transaction. */
@Component
class OrderTransportListener {

    private final OrderTransportService transportService;

    OrderTransportListener(OrderTransportService transportService) {
        this.transportService = transportService;
    }

    @EventListener
    void onBookingChanged(BookingChangedEvent event) {
        transportService.follow(event.booking(), event.type());
    }
}
