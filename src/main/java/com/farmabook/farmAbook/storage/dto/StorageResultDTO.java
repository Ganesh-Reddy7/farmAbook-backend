package com.farmabook.farmAbook.storage.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** What was really paid at the end. */
public record StorageResultDTO(
        @NotNull(message = "Amount is required") @DecimalMin("0") @Digits(integer = 12, fraction = 2) BigDecimal amount,
        boolean paid) {
}
