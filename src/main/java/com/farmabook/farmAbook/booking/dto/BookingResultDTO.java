package com.farmabook.farmAbook.booking.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** What was really done, and what it costs. */
public record BookingResultDTO(
        @NotNull(message = "Quantity is required") @DecimalMin("0.01") @Digits(integer = 6, fraction = 2) BigDecimal quantity,
        @NotNull(message = "Amount is required") @DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal amount,
        boolean paid) {
}
