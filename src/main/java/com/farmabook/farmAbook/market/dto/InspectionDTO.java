package com.farmabook.farmAbook.market.dto;

import com.farmabook.farmAbook.market.enums.QualityGrade;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** A finished inspection, with the crop as it was that day. */
public record InspectionDTO(
        UUID id,
        UUID listingId,
        String cropName,
        String cropDisplayName,
        String variety,
        QualityGrade grade,
        BigDecimal quantity,
        String villageName,
        String districtName,
        String stateName,
        String farmerName,
        boolean passed,
        String note,
        /** Photo of the report, or null. */
        UUID fileId,
        /** Null when it was not saved. */
        String inspectorName,
        LocalDateTime inspectedAt) {
}
