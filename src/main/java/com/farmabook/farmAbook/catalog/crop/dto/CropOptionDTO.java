package com.farmabook.farmAbook.catalog.crop.dto;

import com.farmabook.farmAbook.catalog.crop.entity.VernacularName;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.Map;
import java.util.UUID;

@Data
@AllArgsConstructor
public class CropOptionDTO {
    private UUID id;
    private String cropCode;
    private String cropName;
    private String cropType;
    private String scientificName;
    private String vernacularName; // resolved for the requested state, or full-map fallback if no state given
}
