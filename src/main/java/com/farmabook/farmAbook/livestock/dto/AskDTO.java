package com.farmabook.farmAbook.livestock.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** The amount is for all of them and only counts when the price is negotiable. */
public record AskDTO(
        @NotNull @Min(1) @Max(10000) Integer quantity,
        @DecimalMin("1") @Digits(integer = 10, fraction = 2) BigDecimal amount,
        @Size(max = 500) String note) {
}
