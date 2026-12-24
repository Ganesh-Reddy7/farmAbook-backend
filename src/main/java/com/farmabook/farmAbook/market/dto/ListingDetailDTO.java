package com.farmabook.farmAbook.market.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record ListingDetailDTO(
        ListingDTO listing,
        boolean own,
        BigDecimal moisture,
        LocalDate harvestDate,
        String description,
        UUID villageId,
        String villageName,
        UUID stateId,
        UUID districtId,
        String inspectionNote,
        LocalDateTime inspectedAt,
        List<ListingFileDTO> files,
        BigDecimal msp,
        List<RatingDTO> ratings) {
}
