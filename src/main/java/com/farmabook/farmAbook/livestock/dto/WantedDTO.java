package com.farmabook.farmAbook.livestock.dto;

import com.farmabook.farmAbook.livestock.enums.ListingStatus;
import com.farmabook.farmAbook.livestock.enums.Sex;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** PIN code and status note are only for who wrote it, and the distance only for others. */
public record WantedDTO(
        UUID id,
        String kindCode,
        String kindName,
        String breedCode,
        String breedName,
        Sex sex,
        int quantity,
        BigDecimal maxPrice,
        BigDecimal minMilk,
        int radiusKm,
        String note,
        boolean mine,
        String ownerName,
        String region,
        Integer distanceKm,
        ListingStatus status,
        LocalDate expiresOn,
        String pincode,
        String statusNote,
        LocalDateTime createdAt) {
}
