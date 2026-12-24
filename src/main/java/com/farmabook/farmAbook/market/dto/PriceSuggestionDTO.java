package com.farmabook.farmAbook.market.dto;

import com.farmabook.farmAbook.market.enums.PriceBasis;

import java.math.BigDecimal;

/** Rupees per quintal. Everything but {@code msp} is null when nothing is known. */
public record PriceSuggestionDTO(
        BigDecimal suggested,
        BigDecimal low,
        BigDecimal high,
        PriceBasis basis,
        long samples,
        BigDecimal msp,
        String mspSeason) {
}
