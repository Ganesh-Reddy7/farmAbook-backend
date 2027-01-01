package com.farmabook.farmAbook.storage.dto;

import com.farmabook.farmAbook.storage.enums.StorageEventType;
import com.farmabook.farmAbook.storage.enums.StorageSide;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Without a booking it is about a storage of the user. */
public record StorageNoticeDTO(
        UUID id,
        StorageEventType type,
        UUID bookingId,
        UUID storageId,
        StorageSide side,
        String person,
        String storageName,
        String goods,
        LocalDate toDay,
        boolean read,
        LocalDateTime createdAt) {
}
