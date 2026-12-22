package com.farmabook.farmAbook.catalog.location.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.OffsetDateTime;
import java.util.UUID;

@Data
@Entity
@Table(name = "villages")
public class Village {

    @Id
    @GeneratedValue
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "village_code", nullable = false, unique = true, length = 10)
    private String villageCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sub_district_id", referencedColumnName = "id", nullable = false)
    private SubDistrict subDistrict;

    @Column(name = "district_id")
    private UUID districtId; // denormalized

    @Column(name = "state_id")
    private UUID stateId; // denormalized

    @Column(name = "sub_district_code", nullable = false, length = 10)
    private String subDistrictCode;

    @Column(name = "district_code", nullable = false, length = 10)
    private String districtCode;

    @Column(name = "state_code", nullable = false, length = 10)
    private String stateCode;

    @Column(name = "village_version")
    private Integer villageVersion;

    @Column(name = "name_en", nullable = false, length = 150)
    private String nameEn;

    @Column(name = "name_local", length = 150)
    private String nameLocal;

    @Column(name = "village_category", length = 50)
    private String villageCategory;

    @Column(name = "village_status", length = 50)
    private String villageStatus;

    @Column(name = "census_2001_code", length = 10)
    private String census2001Code;

    @Column(name = "census_2011_code", length = 10)
    private String census2011Code;

    @Column(name = "created_at", insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private OffsetDateTime updatedAt;
}
