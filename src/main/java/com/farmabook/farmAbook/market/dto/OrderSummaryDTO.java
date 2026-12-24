package com.farmabook.farmAbook.market.dto;

import com.farmabook.farmAbook.market.enums.OrderItemStatus;
import com.farmabook.farmAbook.market.enums.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** For a seller, quantity and amount are those of the own items. */
public record OrderSummaryDTO(
        UUID id,
        long orderNumber,
        UUID cropId,
        String cropName,
        String cropDisplayName,
        BigDecimal quantity,
        BigDecimal amount,
        int farmers,
        PersonDTO buyer,
        OrderStatus status,
        OrderItemStatus itemStatus,
        LocalDateTime dueAt,
        LocalDateTime createdAt) {
}
