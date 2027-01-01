package com.farmabook.farmAbook.shop.dto;

import com.farmabook.farmAbook.shop.enums.OrderStatus;
import com.farmabook.farmAbook.shop.enums.ShopSide;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** Seen from one side: [person] and [phone] are of the other one. [title] is the first product. */
public record OrderDTO(
        UUID id,
        long orderNo,
        ShopSide side,
        UUID shopId,
        String person,
        String phone,
        String title,
        String categoryCode,
        int products,
        BigDecimal amount,
        boolean delivery,
        OrderStatus status,
        LocalDateTime paidAt,
        LocalDateTime answerBy,
        LocalDateTime createdAt) {
}
