package com.farmabook.farmAbook.market.dto;

import java.math.BigDecimal;

/** What waits for the user, shown above the tabs of the market. */
public record MarketSummaryDTO(long onSale, long offersToAnswer, long ordersToDo, BigDecimal moneyComing, long unread) {
}
