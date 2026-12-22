package com.farmabook.farmAbook.cropMetaData.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.UUID;

@Data
@AllArgsConstructor
public class CropCategoryOptionDTO {
    private UUID id;
    private String name;
}
