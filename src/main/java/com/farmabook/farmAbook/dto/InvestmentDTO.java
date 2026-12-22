package com.farmabook.farmAbook.dto;

import lombok.Data;
import com.farmabook.farmAbook.enums.Season;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class InvestmentDTO {
    private UUID investmentId;
    private Double amount;
    private Double remainingAmount;
    private String description;
    private String date;
    private UUID cycleId;
    private String cropName;
    private String cropDisplayName;
    private Integer year;
    private  Season season;
}