package com.farmabook.farmAbook.cultivation.dto;

import com.farmabook.farmAbook.cultivation.enums.Season;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Data
public class ParcelCropCycleRequestDTO {

    @NotNull(message = "Crop is required")
    private UUID cropId;

    @NotNull(message = "Year is required")
    private Integer year;

    @NotNull(message = "Season is required")
    private Season season;

    @DecimalMin(value = "0.01", message = "Area must be greater than 0")
    private BigDecimal area; // optional — defaults to full parcel area if omitted

    private LocalDate sowingDate;
    private LocalDate expectedHarvestDate;
}
