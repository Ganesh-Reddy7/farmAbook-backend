package com.farmabook.farmAbook.booking.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Where goods go, what they are and how many quintals. */
public record TripRequestDTO(
        @NotNull(message = "PIN code is required") @Pattern(regexp = "[1-9]\\d{5}", message = "PIN code must have 6 digits") String toPincode,
        @NotBlank(message = "Place is required") @Size(max = 300) String toPlace,
        @NotBlank(message = "Goods are required") @Size(max = 100) String goods,
        @NotNull(message = "Load is required") @DecimalMin("0.01") @Digits(integer = 6, fraction = 2) BigDecimal loadQuintals) {
}
