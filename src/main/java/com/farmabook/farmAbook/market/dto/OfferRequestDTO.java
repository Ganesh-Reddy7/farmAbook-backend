package com.farmabook.farmAbook.market.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record OfferRequestDTO(
        @NotNull(message = "Quantity is required") @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal quantity,
        @NotNull(message = "Price is required") @DecimalMin("1") @Digits(integer = 8, fraction = 2) BigDecimal price,
        @Size(max = 300) String message) {
}
