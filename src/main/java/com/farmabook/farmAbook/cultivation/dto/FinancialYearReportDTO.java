package com.farmabook.farmAbook.cultivation.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
public class FinancialYearReportDTO {
    private int year; // starting year of the financial year (April to March)
    private BigDecimal totalInvestment;
    private BigDecimal totalRemaining; // not paid yet
    private BigDecimal totalReturns;
    private BigDecimal totalProduction;
    private BigDecimal profitOrLoss;
    private BigDecimal profitPercentage; // 0 when nothing was invested
}
