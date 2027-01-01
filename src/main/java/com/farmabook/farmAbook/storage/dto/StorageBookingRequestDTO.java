package com.farmabook.farmAbook.storage.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record StorageBookingRequestDTO(
        @NotBlank(message = "Goods are required") @Size(max = 100) String goods,
        @NotNull @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal quantity,
        @Min(1) @Max(1000000) Integer bags,
        @NotNull(message = "First day is required") LocalDate fromDay,
        @NotNull @Min(1) @Max(24) Short months,
        @Size(max = 500) String note) {
}
