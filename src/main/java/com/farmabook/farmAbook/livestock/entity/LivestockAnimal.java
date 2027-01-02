package com.farmabook.farmAbook.livestock.entity;

import com.farmabook.farmAbook.livestock.enums.PriceFor;
import com.farmabook.farmAbook.livestock.enums.RaisedFor;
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
import java.time.LocalDate;

/** One animal for sale, or a group that is alike. All details are what the seller says. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "livestock_animals")
public class LivestockAnimal extends Listing {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 6)
    private Sex sex;

    @Column(nullable = false)
    private Short ageMonths;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 4)
    private PriceFor priceFor;

    @Column(nullable = false)
    private Boolean isNegotiable = false;

    /** Litres a day. */
    @Column(precision = 4, scale = 1)
    private BigDecimal milkLitres;

    private Short calvings;

    @Column(nullable = false)
    private Boolean isPregnant = false;

    @Column(nullable = false)
    private Boolean hasCalf = false;

    @Column(nullable = false)
    private Boolean isTrained = false;

    @Column(precision = 6, scale = 1)
    private BigDecimal weightKg;

    @Enumerated(EnumType.STRING)
    @Column(length = 4)
    private RaisedFor raisedFor;

    /** Null when the seller does not know. */
    private Boolean isVaccinated;

    private LocalDate vaccinatedOn;

    @Column(length = 300)
    private String healthNote;

    /** Only for who the seller agreed with, as is the place. */
    @Column(length = 12)
    private String earTag;

    @Column(length = 1000)
    private String description;

    @Column(nullable = false, length = 300)
    private String place;
}
