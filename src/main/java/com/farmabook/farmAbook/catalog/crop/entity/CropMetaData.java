package com.farmabook.farmAbook.catalog.crop.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Data
@Entity
@Table(name = "crops")
public class CropMetaData {

    /** states.state_code (the government LGD number) to the keys used in vernacular_names. */
    private static final Map<String, String> NAME_KEYS = Map.ofEntries(
            Map.entry("8", "rj"),   // Rajasthan
            Map.entry("9", "up"),   // Uttar Pradesh
            Map.entry("18", "as"),  // Assam
            Map.entry("21", "od"),  // Odisha
            Map.entry("23", "mp"),  // Madhya Pradesh
            Map.entry("24", "gj"),  // Gujarat
            Map.entry("27", "mh"),  // Maharashtra
            Map.entry("28", "ap"),  // Andhra Pradesh
            Map.entry("29", "ka"),  // Karnataka
            Map.entry("32", "kl"),  // Kerala
            Map.entry("33", "tn"),  // Tamil Nadu
            Map.entry("36", "tg"),  // Telangana
            // Hindi-speaking states without a list of their own
            Map.entry("2", "hi"),   // Himachal Pradesh
            Map.entry("5", "hi"),   // Uttarakhand
            Map.entry("6", "hi"),   // Haryana
            Map.entry("7", "hi"),   // Delhi
            Map.entry("10", "hi"),  // Bihar
            Map.entry("20", "hi"),  // Jharkhand
            Map.entry("22", "hi")   // Chhattisgarh
    );

    /** Languages of the app to the keys used in vernacular_names, best first. */
    private static final Map<String, List<String>> LANGUAGE_KEYS = Map.of(
            "te", List.of("tg", "ap"),
            "hi", List.of("hi"));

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

    /** The name in a language ("te", "hi"), or null when the crop has none in it. */
    public String getNameInLanguage(String language) {
        if (vernacularNames == null) {
            return null;
        }
        return LANGUAGE_KEYS.getOrDefault(language, List.of()).stream()
                .map(vernacularNames::get)
                .filter(Objects::nonNull)
                .map(entry -> entry.getNameLocal() != null ? entry.getNameLocal() : entry.getName())
                .filter(name -> name != null && !name.isBlank())
                .findFirst()
                .orElse(null);
    }

    // Returns the best available name for a given state code, falling back to the crop's default English name
    public String getVernacularName(String stateCode) {
        if (vernacularNames == null || stateCode == null) {
            return cropName;
        }
        VernacularName entry = vernacularNames.get(NAME_KEYS.getOrDefault(stateCode, stateCode.toLowerCase()));
        if (entry == null) {
            return cropName;
        }
        String best = entry.bestDisplayName();
        return (best != null && !best.isBlank()) ? best : cropName;
    }
}
