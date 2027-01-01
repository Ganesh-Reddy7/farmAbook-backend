package com.farmabook.farmAbook.trends.dto;

import com.farmabook.farmAbook.trends.enums.DemandLevel;
import com.farmabook.farmAbook.trends.enums.DemandReason;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** How a crop sells, with the reasons. Prices are in rupees per quintal. */
public record DemandDTO(
        DemandLevel level,
        List<DemandReason> reasons,
        /** To open its mandi prices, or null without a price. */
        UUID commodityId,
        BigDecimal price,
        /** In percent, or null when too few markets have a price before. */
        BigDecimal change,
        /** Over how many days the change is. */
        Integer changeDays,
        BigDecimal msp,
        LocalDate priceDate) {
}
