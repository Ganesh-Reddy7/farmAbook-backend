package com.farmabook.farmAbook.market.dto;

import com.farmabook.farmAbook.market.enums.NotificationType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record NotificationDTO(
        UUID id,
        NotificationType type,
        UUID orderId,
        UUID listingId,
        String cropName,
        String cropDisplayName,
        String person,
        BigDecimal amount,
        boolean read,
        LocalDateTime createdAt) {
}
