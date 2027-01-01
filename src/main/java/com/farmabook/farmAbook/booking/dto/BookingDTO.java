package com.farmabook.farmAbook.booking.dto;

import com.farmabook.farmAbook.booking.enums.BookingSide;
import com.farmabook.farmAbook.booking.enums.BookingStatus;
import com.farmabook.farmAbook.booking.enums.CancelReason;
import com.farmabook.farmAbook.booking.enums.PriceUnit;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

/**
 * A booking as one side sees it: person and phone are those of the other side. The phone is missing once the booking
 * was declined, cancelled or has expired.
 */
public record BookingDTO(
        UUID id,
        long bookingNo,
        BookingSide side,
        UUID offeringId,
        String typeCode,
        String typeName,
        String workCode,
        String workName,
        PriceUnit unit,
        String person,
        String phone,
        LocalDate day,
        int days,
        Short workers,
        LocalTime start,
        LocalTime end,
        String pincode,
        String place,
        String district,
        int distanceKm,
        String note,
        TripDTO trip,
        BigDecimal price,
        BigDecimal quantity,
        BigDecimal amount,
        BigDecimal finalQuantity,
        BigDecimal finalAmount,
        LocalDateTime paidAt,
        BookingStatus status,
        CancelReason reason,
        String reasonNote,
        LocalDateTime answerBy,
        boolean rated,
        LocalDateTime createdAt) {
}
