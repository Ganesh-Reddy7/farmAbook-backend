package com.farmabook.farmAbook.market.dto;

import java.math.BigDecimal;
import java.util.List;

public record QuoteDTO(
        List<QuoteLineDTO> lines,
        BigDecimal quantity,
        BigDecimal missingQuantity,
        BigDecimal total,
        BigDecimal averagePrice,
        PriceSuggestionDTO priceSuggestion) {
}
