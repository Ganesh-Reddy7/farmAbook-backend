package com.farmabook.farmAbook.trends.dto;

import com.farmabook.farmAbook.trends.enums.AreaLevel;
import com.farmabook.farmAbook.trends.enums.TrendSource;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** One crop at all places of the farmer. */
public record CropTrendDTO(
        UUID cropId,
        String cropName,
        String cropDisplayName,
        TrendSource source,
        Integer year,
        List<LevelDTO> levels,
        /** In the state of the farmer, or all of India without one. */
        DemandDTO demand,
        UUID stateId,
        String stateName) {

    /** The figures are null when too few farmers sow it there. */
    public record LevelDTO(AreaLevel level, String name, BigDecimal acres, BigDecimal share, Long farmers,
                           /** 1 for the most sown crop. */
                           Integer rank, int crops) {
    }
}
