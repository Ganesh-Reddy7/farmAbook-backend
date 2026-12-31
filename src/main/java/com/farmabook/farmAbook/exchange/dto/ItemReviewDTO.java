package com.farmabook.farmAbook.exchange.dto;

import com.farmabook.farmAbook.exchange.enums.ReportReason;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** An item that was reported or removed, for admins. */
public record ItemReviewDTO(
        ItemDTO item,
        String description,
        List<UUID> photoIds,
        String ownerName,
        String ownerPhone,
        String statusNote,
        List<Report> reports) {

    public record Report(ReportReason reason, String note, LocalDateTime createdAt) {
    }
}
