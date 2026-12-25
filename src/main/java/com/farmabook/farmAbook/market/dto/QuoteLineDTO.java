package com.farmabook.farmAbook.market.dto;

import java.math.BigDecimal;

public record QuoteLineDTO(ListingDTO listing, BigDecimal quantity, BigDecimal amount) {
}
