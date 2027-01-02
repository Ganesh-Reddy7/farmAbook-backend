package com.farmabook.farmAbook.livestock.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** What was paid in the end, for all of them. */
public record SoldDTO(@NotNull @DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal amount) {
}
