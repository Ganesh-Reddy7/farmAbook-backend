package com.farmabook.farmAbook.market.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

/** {@code price} is the one the buyer saw. The order is refused when it has changed. */
public record OrderLineDTO(
        @NotNull UUID listingId,
        @NotNull @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal quantity,
        @NotNull BigDecimal price) {
}
