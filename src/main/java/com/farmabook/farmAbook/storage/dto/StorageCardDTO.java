package com.farmabook.farmAbook.storage.dto;

import com.farmabook.farmAbook.storage.enums.StorageStatus;

import java.math.BigDecimal;
import java.util.UUID;

/** A storage in a list. [free] is the space left in the time asked for, or now. */
public record StorageCardDTO(
        UUID id,
        String typeCode,
        String typeName,
        String name,
        String goods,
        String region,
        Integer distanceKm,
        BigDecimal capacity,
        BigDecimal free,
        BigDecimal price,
        BigDecimal temperatureLow,
        BigDecimal temperatureHigh,
        BigDecimal rating,
        int ratingCount,
        UUID photoId,
        StorageStatus status,
        boolean open) {
}
