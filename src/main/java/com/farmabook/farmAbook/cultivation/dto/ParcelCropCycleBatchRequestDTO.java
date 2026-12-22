package com.farmabook.farmAbook.cultivation.dto;

import com.farmabook.farmAbook.cultivation.enums.Season;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class ParcelCropCycleBatchRequestDTO {
    @NotNull(message = "Year is required")
    private Integer year;

    @NotNull(message = "Season is required")
    private Season season;

    @NotEmpty(message = "At least one crop allocation is required")
    @Valid
    private List<ParcelCropAllocationDTO> crops;

    private boolean allowOverAllocation = false; // farmer explicitly confirms intercropping when true
}
