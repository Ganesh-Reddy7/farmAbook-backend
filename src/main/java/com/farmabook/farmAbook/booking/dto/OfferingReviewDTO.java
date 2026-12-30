package com.farmabook.farmAbook.booking.dto;

import com.farmabook.farmAbook.booking.enums.OfferingStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** What an admin sees of a service. The document is only there until the decision. */
public record OfferingReviewDTO(
        UUID id,
        String typeCode,
        String typeName,
        String licence,
        String licenceNumber,
        String name,
        String phone,
        String about,
        String pincode,
        String place,
        String district,
        int radiusKm,
        int machines,
        List<WorkPriceDTO> prices,
        OfferingStatus status,
        String statusNote,
        int jobsDone,
        LocalDateTime submittedAt) {
}
