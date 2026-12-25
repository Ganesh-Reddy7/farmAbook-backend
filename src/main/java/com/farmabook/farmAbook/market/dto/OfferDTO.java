package com.farmabook.farmAbook.market.dto;

import com.farmabook.farmAbook.market.enums.OfferStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record OfferDTO(
        UUID id,
        ListingDTO listing,
        PersonDTO buyer,
        BigDecimal quantity,
        BigDecimal price,
        BigDecimal counterPrice,
        String message,
        OfferStatus status,
        LocalDateTime expiresAt,
        LocalDateTime createdAt) {
}
