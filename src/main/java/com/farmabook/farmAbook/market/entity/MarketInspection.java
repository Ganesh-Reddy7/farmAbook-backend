package com.farmabook.farmAbook.market.entity;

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
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** A finished inspection. Stays as it is when the farmer changes the listing. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "market_inspections")
public class MarketInspection {

    @Id
    @UuidGenerator
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "listing_id", nullable = false)
    private MarketListing listing;

    /** Null for results from before inspectors were saved. */
    @Column(name = "inspector_id")
    private UUID inspectorId;

    @Column(name = "inspector_name")
    private String inspectorName;

    @Column(nullable = false)
    private boolean passed;

    @Column(nullable = false, length = 500)
    private String note;

    /** Variety, grade and quantity on the day of the inspection. */
    @Column(length = 100)
    private String variety;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 5)
    private QualityGrade grade;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal quantity;

    @Column(name = "file_id")
    private UUID fileId;

    @Column(name = "inspected_at", nullable = false)
    private LocalDateTime inspectedAt;
}
