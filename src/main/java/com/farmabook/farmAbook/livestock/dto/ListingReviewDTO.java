package com.farmabook.farmAbook.livestock.dto;

import com.farmabook.farmAbook.livestock.enums.ReportReason;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** A listing that was reported or removed, for admins. Either an animal or a wanted post. */
public record ListingReviewDTO(
        AnimalDTO animal,
        WantedDTO wanted,
        String description,
        String healthNote,
        List<UUID> photoIds,
        String ownerName,
        String ownerPhone,
        String statusNote,
        List<Report> reports) {

    public record Report(ReportReason reason, String note, LocalDateTime createdAt) {
    }
}
