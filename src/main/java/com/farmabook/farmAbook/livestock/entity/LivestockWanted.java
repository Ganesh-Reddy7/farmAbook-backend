package com.farmabook.farmAbook.livestock.entity;

import com.farmabook.farmAbook.livestock.enums.Sex;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/** What somebody wants to buy. Null means that it does not matter. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "livestock_wanted")
public class LivestockWanted extends Listing {

    @Enumerated(EnumType.STRING)
    @Column(length = 6)
    private Sex sex;

    /** For one animal. */
    @Column(precision = 12, scale = 2)
    private BigDecimal maxPrice;

    @Column(precision = 4, scale = 1)
    private BigDecimal minMilk;

    @Column(nullable = false)
    private Short radiusKm;

    @Column(length = 500)
    private String note;
}
