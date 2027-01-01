package com.farmabook.farmAbook.shop.dto;

import java.util.List;
import java.util.UUID;

/** [orderable] is false when it cannot be ordered now, for example as the shop is closed. */
public record ProductDetailDTO(
        ProductCardDTO product,
        boolean mine,
        boolean orderable,
        boolean byEnquiry,
        boolean poison,
        boolean reported,
        String composition,
        String description,
        String usedFor,
        String registrationNo,
        String statusNote,
        List<UUID> photoIds,
        ShopDetailDTO shop) {
}
