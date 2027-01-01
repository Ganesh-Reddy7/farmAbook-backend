package com.farmabook.farmAbook.shop.dto;

import com.farmabook.farmAbook.shop.enums.LabelColour;
import com.farmabook.farmAbook.shop.enums.ProductStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** A product in a list. It is not licensed while an admin has not approved what its category needs. */
public record ProductCardDTO(
        UUID id,
        String categoryCode,
        String categoryName,
        String name,
        String brand,
        String pack,
        BigDecimal mrp,
        BigDecimal price,
        int stock,
        boolean pickupOnly,
        LocalDate expiresOn,
        LabelColour labelColour,
        UUID photoId,
        ProductStatus status,
        boolean licensed,
        UUID shopId,
        String shopName,
        String region,
        Integer distanceKm,
        BigDecimal rating,
        int ratingCount) {
}
