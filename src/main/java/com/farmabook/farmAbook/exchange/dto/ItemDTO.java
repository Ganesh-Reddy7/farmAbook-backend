package com.farmabook.farmAbook.exchange.dto;

import com.farmabook.farmAbook.exchange.enums.ItemCondition;
import com.farmabook.farmAbook.exchange.enums.ItemStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** In a list. The distance is null for the own ones, and only these have the number of open requests. */
public record ItemDTO(
        UUID id,
        String kindCode,
        String kindName,
        String title,
        ItemCondition condition,
        int quantity,
        BigDecimal rentPrice,
        BigDecimal salePrice,
        boolean negotiable,
        String region,
        Integer distanceKm,
        UUID photoId,
        ItemStatus status,
        long requests,
        LocalDateTime createdAt) {
}
