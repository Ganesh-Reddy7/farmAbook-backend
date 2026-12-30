package com.farmabook.farmAbook.booking.entity;

import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

/** The limits are for one booking and can be missing. */
@Embeddable
public record WorkPrice(BigDecimal price, BigDecimal minQuantity, BigDecimal maxQuantity) {

    public boolean accepts(BigDecimal quantity) {
        return (minQuantity == null || quantity.compareTo(minQuantity) >= 0)
                && (maxQuantity == null || quantity.compareTo(maxQuantity) <= 0);
    }
}
