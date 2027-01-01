package com.farmabook.farmAbook.storage.dto;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** The licence and the note of an admin are only for the owner. */
public record StorageDetailDTO(
        StorageCardDTO storage,
        boolean mine,
        String about,
        String phone,
        String pincode,
        String place,
        BigDecimal handling,
        BigDecimal minQuantity,
        int minMonths,
        boolean insured,
        boolean givesReceipt,
        LocalTime opensAt,
        LocalTime closesAt,
        Short closedWeekday,
        String licenceNumber,
        String statusNote,
        List<UUID> photoIds,
        List<StorageReviewDTO> reviews) {
}
