package com.farmabook.farmAbook.booking.dto;

import com.farmabook.farmAbook.booking.enums.PriceUnit;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** One provider in the search. The price is that of the chosen work, otherwise the lowest one. */
public record ProviderCardDTO(
        UUID offeringId,
        String name,
        String place,
        String district,
        int distanceKm,
        BigDecimal rating,
        int ratingCount,
        int jobsDone,
        int machines,
        BigDecimal price,
        PriceUnit unit,
        String workName,
        LocalDate nextFree) {
}
