package com.farmabook.farmAbook.cultivation.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Data
public class ParcelCropAllocationDTO {
    @NotNull(message = "Crop is required")
    private UUID cropId;

    @NotNull(message = "Area is required")
    @DecimalMin(value = "0.01", message = "Area must be greater than 0")
    private BigDecimal area;

    private LocalDate sowingDate;
    private LocalDate expectedHarvestDate;
}
