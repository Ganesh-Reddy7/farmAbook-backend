package com.farmabook.farmAbook.shop.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record ShopCardDTO(
        UUID id,
        String name,
        String region,
        Integer distanceKm,
        List<String> categories,
        Integer deliveryKm,
        BigDecimal rating,
        int ratingCount,
        boolean open) {
}
