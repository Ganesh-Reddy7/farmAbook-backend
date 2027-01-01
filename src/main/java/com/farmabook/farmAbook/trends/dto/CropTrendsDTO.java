package com.farmabook.farmAbook.trends.dto;

import com.farmabook.farmAbook.cultivation.enums.Season;
import com.farmabook.farmAbook.trends.enums.AreaLevel;
import com.farmabook.farmAbook.trends.enums.TrendSource;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** What is sown at a place, the most first. */
public record CropTrendsDTO(
        TrendSource source,
        AreaLevel level,
        /** Year of the figures. Null when the source has none at all. */
        Integer year,
        /** Null for all seasons. */
        Season season,
        /** False when too few farmers recorded something there; then there are no figures. */
        boolean enough,
        /** Null for government figures. */
        Long farmers,
        /** The places of the farmer this source knows, the smallest first. */
        List<PlaceDTO> places,
        List<SownCropDTO> crops) {

    public record PlaceDTO(AreaLevel level, /** Null for India. */ String name) {
    }

    public record SownCropDTO(
            UUID cropId,
            String cropName,
            String cropDisplayName,
            BigDecimal acres,
            /** In percent of the crops shown. */
            BigDecimal share,
            Long farmers,
            /** The share in the year before, or null when it cannot be compared. */
            BigDecimal shareBefore,
            DemandDTO demand) {
    }
}
