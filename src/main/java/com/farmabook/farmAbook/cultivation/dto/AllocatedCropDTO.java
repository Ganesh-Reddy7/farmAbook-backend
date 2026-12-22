package com.farmabook.farmAbook.cultivation.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@AllArgsConstructor
public class AllocatedCropDTO {
    private UUID cropId;
    private String cropName;
    private BigDecimal area;
}
