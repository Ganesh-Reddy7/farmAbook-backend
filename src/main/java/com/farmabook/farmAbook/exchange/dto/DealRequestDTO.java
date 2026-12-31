package com.farmabook.farmAbook.exchange.dto;

import com.farmabook.farmAbook.exchange.enums.DealType;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Days are only for renting. A price is only read when buying something negotiable, as an offer for one piece. */
public record DealRequestDTO(
        @NotNull(message = "Type is required") DealType type,
        @NotNull @Min(1) @Max(10000) Integer quantity,
        LocalDate fromDay,
        LocalDate toDay,
        @DecimalMin("1") @Digits(integer = 8, fraction = 2) BigDecimal price,
        @Size(max = 500) String note) {
}
