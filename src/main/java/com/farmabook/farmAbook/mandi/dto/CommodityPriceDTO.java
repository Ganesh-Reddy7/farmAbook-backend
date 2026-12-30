package com.farmabook.farmAbook.mandi.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Latest prices of a commodity over the markets of a region, in rupees per quintal. */
public record CommodityPriceDTO(
        UUID id,
        String name,
        /** In the language of the request, or null. */
        String displayName,
        UUID cropId,
        /** Crops a farmer can have sown to get this price. */
        List<UUID> farmCropIds,
        long markets,
        BigDecimal lowest,
        BigDecimal average,
        BigDecimal highest,
        /** Difference to the market day before, or null when there is none to compare with. */
        BigDecimal change,
        /** The change in percent of the price before in the same markets, with one decimal. */
        BigDecimal changePercent,
        /** Markets with a price before; only they count for the change. */
        long comparedMarkets,
        LocalDate lastDate,
        boolean followed) {
}
