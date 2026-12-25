package com.farmabook.farmAbook.mandi.service;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One row of the AGMARKNET feed, checked and cleaned. */
public record FeedPrice(
        String state,
        String district,
        String market,
        String commodity,
        String variety,
        String grade,
        LocalDate date,
        BigDecimal low,
        BigDecimal modal,
        BigDecimal high) {
}
