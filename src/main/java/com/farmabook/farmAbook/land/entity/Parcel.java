package com.farmabook.farmAbook.land.entity;

import com.farmabook.farmAbook.catalog.location.entity.District;
import com.farmabook.farmAbook.catalog.location.entity.State;
import com.farmabook.farmAbook.catalog.location.entity.SubDistrict;
import com.farmabook.farmAbook.catalog.location.entity.Village;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.land.enums.AreaUnit;
import com.farmabook.farmAbook.land.enums.DocumentType;
import com.farmabook.farmAbook.land.enums.IrrigationType;
import com.farmabook.farmAbook.land.enums.OwnershipType;
import com.farmabook.farmAbook.land.enums.SurveyNumberType;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Entity
@Table(name = "parcels")
public class Parcel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @UuidGenerator
    @Column(name = "parcel_id", updatable = false, nullable = false, unique = true)
    private UUID parcelId;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "farmer_id", referencedColumnName = "farmer_id", nullable = false)
    private Farmer farmer;

    // Location — proper relations, derived from village server-side (same pattern as Farmer)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "state_id", referencedColumnName = "id")
    private State state;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "district_id", referencedColumnName = "id")
    private District district;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sub_district_id", referencedColumnName = "id")
    private SubDistrict subDistrict;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "village_id", referencedColumnName = "id")
    private Village village;

    @Column(name = "pincode")
    private String pincode;

    // Identification
    @Column(name = "survey_number")
    private String surveyNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "survey_number_type", length = 20)
    private SurveyNumberType surveyNumberType;

    @Column(name = "khata_number")
    private String khataNumber;

    // Area
    @Column(name = "area", precision = 12, scale = 4)
    private BigDecimal area;

    @Enumerated(EnumType.STRING)
    @Column(name = "area_unit", length = 20)
    private AreaUnit areaUnit;

    @Column(name = "area_in_acres", precision = 12, scale = 4)
    private BigDecimal areaInAcres; // normalized, computed server-side

    // Geo
    @Column(name = "latitude")
    private Double latitude;

    @Column(name = "longitude")
    private Double longitude;

    // Ownership
    @Enumerated(EnumType.STRING)
    @Column(name = "ownership_type", length = 30)
    private OwnershipType ownershipType;

    @Column(name = "owner_name_as_per_record")
    private String ownerNameAsPerRecord;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", length = 30)
    private DocumentType documentType;

    @Column(name = "document_number")
    private String documentNumber;

    @Column(name = "document_url")
    private String documentUrl;

    // Agri attributes
    @Column(name = "soil_type")
    private String soilType;

    @Enumerated(EnumType.STRING)
    @Column(name = "irrigation_type", length = 20)
    private IrrigationType irrigationType;

    @Column(name = "current_crop_type")
    private String currentCropType;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}