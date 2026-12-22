package com.farmabook.farmAbook.cropMetaData.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

@Data
@Entity
@Table(name = "crops")
public class CropMetaData {

    @Id
    @GeneratedValue
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "crop_code", nullable = false, unique = true, length = 20)
    private String cropCode;

    @Column(name = "crop_name", nullable = false, length = 200)
    private String cropName;

    @Column(name = "crop_type", length = 100)
    private String cropType;

    @Column(name = "scientific_name", length = 300)
    private String scientificName;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", referencedColumnName = "id", nullable = false)
    private CropCategory category;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "vernacular_names", nullable = false, columnDefinition = "jsonb")
    private Map<String, VernacularName> vernacularNames;

    @Column(name = "created_at", insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private OffsetDateTime updatedAt;

    // Returns the best available name for a given state code, falling back to the crop's default English name
    public String getVernacularName(String stateCode) {
        if (vernacularNames == null || stateCode == null) {
            return cropName;
        }
        VernacularName entry = vernacularNames.get(stateCode.toLowerCase());
        if (entry == null) {
            return cropName;
        }
        String best = entry.bestDisplayName();
        return (best != null && !best.isBlank()) ? best : cropName;
    }
}
