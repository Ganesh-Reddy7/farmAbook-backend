package com.farmabook.farmAbook.market.dto;

import com.farmabook.farmAbook.market.enums.BuyerType;
import com.farmabook.farmAbook.market.enums.VerificationDocument;

import java.time.LocalDateTime;
import java.util.UUID;

public record VerificationDTO(
        UUID userId,
        String name,
        String phone,
        BuyerType buyerType,
        String address,
        VerificationDocument documentType,
        String image,
        LocalDateTime submittedAt) {
}
