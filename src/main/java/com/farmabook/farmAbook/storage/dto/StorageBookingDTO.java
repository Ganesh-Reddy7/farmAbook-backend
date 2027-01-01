package com.farmabook.farmAbook.storage.dto;

import com.farmabook.farmAbook.storage.enums.StorageBookingStatus;
import com.farmabook.farmAbook.storage.enums.StorageSide;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Seen from one side: [person] and [phone] are of the other one. */
public record StorageBookingDTO(
        UUID id,
        long bookingNo,
        StorageSide side,
        UUID storageId,
        String typeCode,
        String storageName,
        String region,
        String person,
        String phone,
        String goods,
        BigDecimal quantity,
        Integer bags,
        BigDecimal remaining,
        LocalDate fromDay,
        LocalDate toDay,
        int months,
        BigDecimal price,
        BigDecimal handling,
        BigDecimal amount,
        BigDecimal finalAmount,
        LocalDateTime paidAt,
        StorageBookingStatus status,
        LocalDateTime answerBy,
        LocalDateTime createdAt) {
}
