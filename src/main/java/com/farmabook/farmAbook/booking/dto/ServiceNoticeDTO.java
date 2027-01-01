package com.farmabook.farmAbook.booking.dto;

import com.farmabook.farmAbook.booking.enums.BookingSide;
import com.farmabook.farmAbook.booking.enums.ServiceEventType;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Something the other side or an admin did, or bad weather. Without a booking it is about a service of the provider.
 *
 * @param detail the kind of weather, null for everything else
 */
public record ServiceNoticeDTO(
        UUID id,
        ServiceEventType type,
        UUID bookingId,
        BookingSide side,
        String person,
        String detail,
        String serviceName,
        LocalDate day,
        LocalTime start,
        boolean read,
        LocalDateTime createdAt) {
}
