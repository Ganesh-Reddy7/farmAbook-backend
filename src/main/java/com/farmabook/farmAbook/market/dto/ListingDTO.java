package com.farmabook.farmAbook.market.dto;

import com.farmabook.farmAbook.market.enums.InspectionStatus;
import com.farmabook.farmAbook.market.enums.ListingStatus;
import com.farmabook.farmAbook.market.enums.QualityGrade;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** A listing in a list. */
public record ListingDTO(
        UUID id,
        UUID cropId,
        String cropName,
        String cropDisplayName,
        String variety,
        BigDecimal quantity,
        BigDecimal minOrderQuantity,
        BigDecimal price,
        boolean negotiable,
        QualityGrade grade,
        boolean organic,
        LocalDate availableFrom,
        String districtName,
        String stateName,
        ListingStatus status,
        InspectionStatus inspectionStatus,
        PersonDTO seller,
        UUID photoId) {
}
