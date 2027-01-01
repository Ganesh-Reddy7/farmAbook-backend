package com.farmabook.farmAbook.storage.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** The goods arrived. The quantity is what the scale says. */
public record StoreRequestDTO(
        @NotNull @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal quantity,
        @Min(1) @Max(1000000) Integer bags,
        @Size(max = 60) String lot) {
}
