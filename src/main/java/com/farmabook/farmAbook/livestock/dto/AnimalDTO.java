package com.farmabook.farmAbook.livestock.dto;

import com.farmabook.farmAbook.livestock.enums.ListingStatus;
import com.farmabook.farmAbook.livestock.enums.PriceFor;
import com.farmabook.farmAbook.livestock.enums.Sex;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** In a list. The distance is null for the own ones, and only these have the number of open requests. */
public record AnimalDTO(
        UUID id,
        String kindCode,
        String kindName,
        String breedName,
        Sex sex,
        int ageMonths,
        int quantity,
        BigDecimal price,
        PriceFor priceFor,
        boolean negotiable,
        BigDecimal milkLitres,
        boolean pregnant,
        boolean withCalf,
        String region,
        Integer distanceKm,
        UUID photoId,
        ListingStatus status,
        LocalDate expiresOn,
        long requests,
        LocalDateTime createdAt) {
}
