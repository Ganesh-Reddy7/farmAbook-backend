package com.farmabook.farmAbook.shop.dto;

import com.farmabook.farmAbook.shop.enums.LicenceStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** For the check by an admin. */
public record LicenceReviewDTO(
        UUID id,
        String typeName,
        String number,
        LocalDate validUntil,
        LicenceStatus status,
        String statusNote,
        LocalDateTime submittedAt,
        String shopName,
        String phone,
        String place,
        String region) {
}
