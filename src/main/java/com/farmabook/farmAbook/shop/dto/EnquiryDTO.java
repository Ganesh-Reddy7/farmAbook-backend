package com.farmabook.farmAbook.shop.dto;

import com.farmabook.farmAbook.shop.enums.EnquiryStatus;
import com.farmabook.farmAbook.shop.enums.ShopSide;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Seen from one side: [person] and [phone] are of the other one. */
public record EnquiryDTO(
        UUID id,
        long enquiryNo,
        ShopSide side,
        String person,
        String phone,
        ProductCardDTO product,
        int quantity,
        boolean needsLoan,
        boolean givesOld,
        String message,
        BigDecimal price,
        LocalDate validUntil,
        String answer,
        EnquiryStatus status,
        LocalDateTime createdAt) {
}
