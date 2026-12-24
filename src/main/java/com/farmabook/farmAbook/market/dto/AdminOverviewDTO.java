package com.farmabook.farmAbook.market.dto;

import java.math.BigDecimal;
import java.util.List;

/** What waits for an admin, and how the market does. */
public record AdminOverviewDTO(
        long verifications,
        long payments,
        long payouts,
        long disputes,
        long inspections,
        long activeListings,
        long openOrders,
        BigDecimal moneyHeld,
        BigDecimal salesTotal,
        List<CropSalesDTO> topCrops,
        List<RegionDemandDTO> topRegions,
        List<MonthSalesDTO> months) {
}
