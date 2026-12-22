package com.farmabook.farmAbook.cultivation.dto;

import com.farmabook.farmAbook.cultivation.enums.Season;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Data
public class CropReturnDTO {
    private UUID returnId;
    private LocalDate date;
    private BigDecimal amount;
    private BigDecimal quantity;
    private String description;
    private UUID cycleId;
    private UUID cropId;
    private String cropName;
    private String cropDisplayName;
    private Integer year;
    private Season season;
}
