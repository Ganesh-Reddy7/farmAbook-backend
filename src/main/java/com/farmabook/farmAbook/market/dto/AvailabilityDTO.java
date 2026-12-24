package com.farmabook.farmAbook.market.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** What is on sale of one crop in a region. */
public record AvailabilityDTO(
        UUID cropId,
        String cropName,
        String cropDisplayName,
        long farmers,
        BigDecimal quantity,
        BigDecimal lowestPrice,
        BigDecimal averagePrice,
        BigDecimal highestPrice) {
}
