package com.farmabook.farmAbook.shop.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/** The price is for one piece. */
public record EnquiryAnswerDTO(
        @NotNull(message = "Price is required") @DecimalMin("1") @Digits(integer = 10, fraction = 2) BigDecimal price,
        @NotNull(message = "Last day is required") LocalDate validUntil,
        @Size(max = 500) String answer) {
}
