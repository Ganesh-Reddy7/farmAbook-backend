package com.farmabook.farmAbook.cultivation.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@AllArgsConstructor
public class CropProfitDTO {
    private UUID cropId;
    private String cropName;
    private String cropDisplayName; // in the language of the request, else of the farmer's state
    private BigDecimal totalInvestment;
    private BigDecimal totalReturns;
    private BigDecimal totalProduction;
    private BigDecimal profit;
}
