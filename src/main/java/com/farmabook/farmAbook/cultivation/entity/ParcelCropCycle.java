package com.farmabook.farmAbook.cultivation.entity;

import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;
import com.farmabook.farmAbook.cultivation.enums.Season;
import com.farmabook.farmAbook.land.entity.Parcel;
import com.farmabook.farmAbook.legacy.entity.ReturnEntry;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Entity
@Table(
        name = "parcel_crop_cycles",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_parcel_year_season_crop",
                columnNames = {"parcel_id", "year", "season", "crop_id"}
        )
)
public class ParcelCropCycle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @UuidGenerator
    @Column(name = "cycle_id", updatable = false, nullable = false, unique = true)
    private UUID cycleId;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parcel_id", referencedColumnName = "parcel_id", nullable = false)
    private Parcel parcel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "crop_id", referencedColumnName = "id", nullable = false)
    private CropMetaData crop;

    @Column(name = "year", nullable = false)
    private Integer year;

    @Enumerated(EnumType.STRING)
    @Column(name = "season", nullable = false, length = 20)
    private Season season;

    // Area under THIS crop cycle specifically — may be less than (or, under intercropping, overlap with) the full parcel
    @Column(name = "area", precision = 10, scale = 4)
    private BigDecimal area;

    @Column(name = "sowing_date")
    private LocalDate sowingDate;

    @Column(name = "expected_harvest_date")
    private LocalDate expectedHarvestDate;

    @Column(name = "actual_harvest_date")
    private LocalDate actualHarvestDate;

    // Financial rollups — recalculated from Investment/ReturnEntry child records, never set directly by callers
    @Column(name = "total_investment", precision = 12, scale = 2)
    private BigDecimal totalInvestment = BigDecimal.ZERO;

    @Column(name = "remaining_investment", precision = 12, scale = 2)
    private BigDecimal remainingInvestment = BigDecimal.ZERO;

    @Column(name = "total_returns", precision = 12, scale = 2)
    private BigDecimal totalReturns = BigDecimal.ZERO;

    @Column(name = "total_production", precision = 12, scale = 2)
    private BigDecimal totalProduction = BigDecimal.ZERO;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}