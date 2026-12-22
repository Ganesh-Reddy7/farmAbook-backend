package com.farmabook.farmAbook.catalog.location.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.UUID;

@Data
@AllArgsConstructor
public class LocationOptionDTO {
    private UUID id;
    private String nameEn;
    private String code; // state_code / district_code / sub_district_code / village_code
}