package com.farmabook.farmAbook.booking.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** What farmers see of a provider. Without a PIN code the distance is missing. */
public record OfferingDTO(
        UUID id,
        String typeCode,
        String typeName,
        String name,
        String about,
        String place,
        String district,
        int radiusKm,
        Integer distanceKm,
        boolean reaches,
        boolean bookable,
        boolean own,
        int machines,
        BigDecimal rating,
        int ratingCount,
        int jobsDone,
        List<WorkPriceDTO> prices,
        List<ReviewDTO> reviews) {
}
