package com.farmabook.farmAbook.market.dto;

import com.farmabook.farmAbook.booking.entity.ServiceBooking;
import com.farmabook.farmAbook.booking.enums.BookingStatus;

import java.time.LocalDate;
import java.util.UUID;

/** The vehicle a farmer booked for an order. Only that farmer gets the {@code bookingId}. */
public record TransportDTO(UUID bookingId, BookingStatus status, LocalDate day) {

    public static TransportDTO of(ServiceBooking booking, boolean own) {
        return new TransportDTO(own ? booking.getId() : null, booking.getStatus(), booking.getDay());
    }
}
