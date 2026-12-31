package com.farmabook.farmAbook.booking.entity;

import com.farmabook.farmAbook.catalog.location.entity.Pincode;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/** Where goods go and what they are. The booking itself has the place where they are loaded. */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Embeddable
public class Trip {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "to_pincode")
    private Pincode toPincode;

    @Column(length = 300)
    private String toPlace;

    @Column(length = 100)
    private String goods;

    @Column(precision = 8, scale = 2)
    private BigDecimal loadQuintals;

    /** The lowest charge when it was booked, or null. */
    @Column(precision = 12, scale = 2)
    private BigDecimal minCharge;
}
