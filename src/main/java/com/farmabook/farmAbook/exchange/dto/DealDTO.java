package com.farmabook.farmAbook.exchange.dto;

import com.farmabook.farmAbook.exchange.enums.DealSide;
import com.farmabook.farmAbook.exchange.enums.DealStatus;
import com.farmabook.farmAbook.exchange.enums.DealType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Seen from one side. The phone of the other side is null until the owner agreed. */
public record DealDTO(
        UUID id,
        long dealNo,
        DealSide side,
        DealType type,
        UUID itemId,
        String kindCode,
        String title,
        UUID photoId,
        String person,
        String phone,
        int quantity,
        LocalDate fromDay,
        LocalDate toDay,
        BigDecimal price,
        BigDecimal deposit,
        BigDecimal amount,
        BigDecimal finalAmount,
        LocalDateTime paidAt,
        DealStatus status,
        LocalDateTime answerBy,
        LocalDateTime createdAt) {
}
