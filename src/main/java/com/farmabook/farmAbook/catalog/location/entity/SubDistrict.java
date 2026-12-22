package com.farmabook.farmAbook.catalog.location.entity;
import jakarta.persistence.*;
import lombok.Data;

import java.time.OffsetDateTime;
import java.util.UUID;

@Data
@Entity
@Table(name = "sub_districts")
public class SubDistrict {

    @Id
    @GeneratedValue
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "sub_district_code", nullable = false, unique = true, length = 10)
    private String subDistrictCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "district_id", referencedColumnName = "id", nullable = false)
    private District district;

    @Column(name = "state_id")
    private UUID stateId; // denormalized, nullable per schema — not a managed relation

    @Column(name = "district_code", nullable = false, length = 10)
    private String districtCode;

    @Column(name = "state_code", nullable = false, length = 10)
    private String stateCode;

    @Column(name = "sub_district_version")
    private Integer subDistrictVersion;

    @Column(name = "name_en", nullable = false, length = 100)
    private String nameEn;

    @Column(name = "census_2001_code", length = 10)
    private String census2001Code;

    @Column(name = "census_2011_code", length = 10)
    private String census2011Code;

    @Column(name = "created_at", insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private OffsetDateTime updatedAt;
}
