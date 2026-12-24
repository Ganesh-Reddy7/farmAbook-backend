package com.farmabook.farmAbook.market.entity;

import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;
import com.farmabook.farmAbook.catalog.location.entity.District;
import com.farmabook.farmAbook.catalog.location.entity.State;
import com.farmabook.farmAbook.catalog.location.entity.Village;
import com.farmabook.farmAbook.market.enums.InspectionStatus;
import com.farmabook.farmAbook.market.enums.ListingStatus;
import com.farmabook.farmAbook.market.enums.QualityGrade;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Produce a farmer sells. Quantities are in quintals, prices in rupees per quintal. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "market_listings")
public class MarketListing {

    @Id
    @UuidGenerator
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "seller_id", nullable = false)
    private MarketProfile seller;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "crop_id", nullable = false)
    private CropMetaData crop;

    @Column(length = 100)
    private String variety;

    /** What is still for sale. Orders take from it when they are placed. */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal quantity;

    @Column(name = "min_order_quantity", nullable = false, precision = 12, scale = 2)
    private BigDecimal minOrderQuantity;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private Boolean negotiable;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 5)
    private QualityGrade grade;

    @Column(precision = 4, scale = 1)
    private BigDecimal moisture;

    @Column(nullable = false)
    private Boolean organic;

    @Column(name = "harvest_date")
    private LocalDate harvestDate;

    @Column(name = "available_from", nullable = false)
    private LocalDate availableFrom;

    @Column(length = 1000)
    private String description;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "village_id", nullable = false)
    private Village village;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "district_id", nullable = false)
    private District district;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "state_id", nullable = false)
    private State state;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ListingStatus status = ListingStatus.ACTIVE;

    @Enumerated(EnumType.STRING)
    @Column(name = "inspection_status", nullable = false, length = 10)
    private InspectionStatus inspectionStatus = InspectionStatus.NONE;

    @Column(name = "inspection_note", length = 500)
    private String inspectionNote;

    @Column(name = "inspected_at")
    private LocalDateTime inspectedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public boolean isOnSale() {
        return status == ListingStatus.ACTIVE && quantity.signum() > 0;
    }

    /**
     * What can be ordered at least. The last bit of a listing may be smaller than the farmer's minimum,
     * and could otherwise never be sold.
     */
    public BigDecimal smallestOrder() {
        return minOrderQuantity.min(quantity);
    }
}
