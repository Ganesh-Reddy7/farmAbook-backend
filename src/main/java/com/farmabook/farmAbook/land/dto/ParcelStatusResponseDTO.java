package com.farmabook.farmAbook.land.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class ParcelStatusResponseDTO {
    private boolean hasActiveParcels;
    private long activeParcelCount;
    private long inactiveParcelCount;
    private long totalParcelCount;
}
