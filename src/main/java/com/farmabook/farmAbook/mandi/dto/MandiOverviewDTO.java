package com.farmabook.farmAbook.mandi.dto;

import java.time.LocalDate;
import java.util.List;

public record MandiOverviewDTO(
        /** Day of the newest price of all, or null while there are none. */
        LocalDate updatedOn,
        List<CommodityPriceDTO> commodities,
        /** Followed ones without a recent price in the region. */
        List<CommodityPriceDTO> followedWithoutPrice) {
}
