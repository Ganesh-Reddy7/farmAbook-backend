package com.farmabook.farmAbook.mandi.dto;

import java.math.BigDecimal;
import java.util.List;

public record CommodityDetailDTO(
        CommodityPriceDTO commodity,
        BigDecimal msp,
        String mspSeason,
        /** Best price first. */
        List<MarketPriceDTO> markets) {
}
