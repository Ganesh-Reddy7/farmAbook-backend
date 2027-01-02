package com.farmabook.farmAbook.livestock.dto;

import com.farmabook.farmAbook.livestock.enums.LivestockEventType;
import com.farmabook.farmAbook.livestock.enums.RequestSide;

import java.time.LocalDateTime;
import java.util.UUID;

/** Without a request it is about an animal, or about what the user wants. */
public record LivestockNoticeDTO(
        UUID id,
        LivestockEventType type,
        UUID requestId,
        UUID animalId,
        UUID wantedId,
        RequestSide side,
        String person,
        String kindCode,
        String kindName,
        String breedName,
        boolean read,
        LocalDateTime createdAt) {
}
