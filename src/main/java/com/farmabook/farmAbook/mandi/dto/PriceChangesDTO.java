package com.farmabook.farmAbook.mandi.dto;

import java.time.LocalDate;
import java.util.List;

public record PriceChangesDTO(
        /** Day of the newest price of all, or null while there are none. */
        LocalDate updatedOn,
        /** First day with prices old enough to compare with, or null when there are already. */
        LocalDate availableOn,
        /** The largest change in percent first, up and down together. */
        List<CommodityPriceDTO> changes) {
}
