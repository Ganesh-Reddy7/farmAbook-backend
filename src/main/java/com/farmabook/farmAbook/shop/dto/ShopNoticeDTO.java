package com.farmabook.farmAbook.shop.dto;

import com.farmabook.farmAbook.shop.enums.ShopEventType;
import com.farmabook.farmAbook.shop.enums.ShopSide;

import java.time.LocalDateTime;
import java.util.UUID;

public record ShopNoticeDTO(
        UUID id,
        ShopEventType type,
        ShopSide side,
        UUID orderId,
        UUID enquiryId,
        UUID productId,
        String title,
        String person,
        boolean read,
        LocalDateTime createdAt) {
}
