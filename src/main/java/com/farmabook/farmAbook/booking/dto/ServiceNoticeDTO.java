package com.farmabook.farmAbook.booking.dto;

import com.farmabook.farmAbook.booking.enums.BookingSide;
import com.farmabook.farmAbook.booking.enums.ServiceEventType;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

/** Something the other side or an admin did. Without a booking it is about a service of the provider. */
public record ServiceNoticeDTO(
        UUID id,
        ServiceEventType type,
        UUID bookingId,
        BookingSide side,
        String person,
        String serviceName,
        LocalDate day,
        LocalTime start,
        boolean read,
        LocalDateTime createdAt) {
}
