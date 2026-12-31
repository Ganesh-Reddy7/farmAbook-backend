package com.farmabook.farmAbook.exchange.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** What was really paid at the end, without the deposit. */
public record DealResultDTO(
        @NotNull(message = "Amount is required") @DecimalMin("0") @Digits(integer = 12, fraction = 2) BigDecimal amount,
        boolean paid) {
}
