package com.farmabook.farmAbook.mandi.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record MarketPriceDTO(
        UUID marketId,
        String market,
        String district,
        String state,
        String variety,
        String grade,
        LocalDate date,
        BigDecimal low,
        BigDecimal modal,
        BigDecimal high,
        BigDecimal change) {
}
