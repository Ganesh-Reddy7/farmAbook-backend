package com.farmabook.farmAbook.catalog.crop.entity;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class VernacularName {
    @JsonProperty("name_en")
    private String nameEn;

    @JsonProperty("name_local")
    private String nameLocal;

    @JsonProperty("name")
    private String name; // fallback — present on entries like "hi" that lack name_en/name_local

    // Best available display name for this state: prefer local script, then name_en, then the bare "name" field
    public String bestDisplayName() {
        if (nameLocal != null && !nameLocal.isBlank()) return nameLocal;
        if (nameEn != null && !nameEn.isBlank()) return nameEn;
        return name;
    }

}
