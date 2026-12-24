package com.farmabook.farmAbook.market.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record CounterOfferDTO(
        @NotNull(message = "Price is required") @DecimalMin("1") @Digits(integer = 8, fraction = 2) BigDecimal price) {
}
