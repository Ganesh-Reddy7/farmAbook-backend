package com.farmabook.farmAbook.booking.entity;

import jakarta.persistence.Embeddable;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** The limits are for one booking and can be missing. The lowest charge and the largest load (quintals) are only for KM. */
@Embeddable
public record WorkPrice(BigDecimal price, BigDecimal minQuantity, BigDecimal maxQuantity, BigDecimal minCharge,
                        BigDecimal maxLoad) {

    public boolean accepts(BigDecimal quantity) {
        return (minQuantity == null || quantity.compareTo(minQuantity) >= 0)
                && (maxQuantity == null || quantity.compareTo(maxQuantity) <= 0);
    }

    public BigDecimal amount(BigDecimal quantity) {
        BigDecimal amount = price.multiply(quantity).setScale(2, RoundingMode.HALF_UP);
        return minCharge == null ? amount : amount.max(minCharge);
    }
}
