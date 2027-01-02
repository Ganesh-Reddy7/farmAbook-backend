package com.farmabook.farmAbook.livestock.dto;

import com.farmabook.farmAbook.livestock.enums.RequestSide;
import com.farmabook.farmAbook.livestock.enums.RequestStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** Seen from one side. The phone of the other side is null until the request was accepted. */
public record RequestDTO(
        UUID id,
        long requestNo,
        RequestSide side,
        boolean toAnswer,
        boolean bySeller,
        UUID animalId,
        String kindCode,
        String kindName,
        String breedName,
        UUID photoId,
        String person,
        String phone,
        int quantity,
        BigDecimal amount,
        BigDecimal finalAmount,
        RequestStatus status,
        LocalDateTime answerBy,
        LocalDateTime createdAt) {
}
