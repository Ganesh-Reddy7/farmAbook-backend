package com.farmabook.farmAbook.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@AllArgsConstructor
public class ParcelAreaAvailabilityDTO {
    private BigDecimal parcelTotalArea;
    private BigDecimal alreadyAllocatedArea;
    private BigDecimal availableArea; // may be negative if already over-allocated (intercropping)
    private List<AllocatedCropDTO> existingAllocations;
}
