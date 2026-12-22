package com.farmabook.farmAbook.catalog.location.dto;

import lombok.Data;
import java.util.UUID;

@Data
public class LocationDropdownDTO {
    private UUID id;
    private String name;

    public LocationDropdownDTO(UUID id, String name) {
        this.id = id;
        this.name = name;
    }
}
