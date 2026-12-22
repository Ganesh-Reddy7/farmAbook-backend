package com.farmabook.farmAbook.cultivation.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class CropProfitReportDTO {
    private List<CropProfitDTO> topCrops; // highest profit first
    private List<CropProfitDTO> lowCrops; // lowest profit first
}
