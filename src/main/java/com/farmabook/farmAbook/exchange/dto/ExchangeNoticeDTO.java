package com.farmabook.farmAbook.exchange.dto;

import com.farmabook.farmAbook.exchange.enums.DealSide;
import com.farmabook.farmAbook.exchange.enums.DealType;
import com.farmabook.farmAbook.exchange.enums.ExchangeEventType;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Without a deal it is about an item of the user. */
public record ExchangeNoticeDTO(
        UUID id,
        ExchangeEventType type,
        UUID dealId,
        UUID itemId,
        DealType dealType,
        DealSide side,
        String person,
        String title,
        LocalDate fromDay,
        LocalDate toDay,
        boolean read,
        LocalDateTime createdAt) {
}
