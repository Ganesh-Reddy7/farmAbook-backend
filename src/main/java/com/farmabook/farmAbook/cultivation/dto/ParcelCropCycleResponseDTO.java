package com.farmabook.farmAbook.cultivation.dto;

import com.farmabook.farmAbook.cultivation.enums.Season;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Data
public class ParcelCropCycleResponseDTO {
    private UUID cycleId;
    private UUID parcelId;
    private Integer year;
    private Season season;

    private UUID cropId;
    private String cropName;
    private String cropDisplayName; // in the language of the request, else of the parcel's state

    private BigDecimal area;
    private LocalDate sowingDate;
    private LocalDate expectedHarvestDate;
    private LocalDate actualHarvestDate;

    private BigDecimal totalInvestment;
    private BigDecimal remainingInvestment;
    private BigDecimal totalReturns;
    private BigDecimal totalProduction;

    private boolean areaExceedsParcelSize; // soft warning — true when this + sibling cycles overshoot parcel size
    private Boolean isActive;
}
