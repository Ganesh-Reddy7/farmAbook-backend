package com.farmabook.farmAbook.catalog.crop.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.UUID;

@Data
@AllArgsConstructor
public class CropCategoryOptionDTO {
    private UUID id;
    private String name;
}
