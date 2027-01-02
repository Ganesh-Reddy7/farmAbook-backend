package com.farmabook.farmAbook.livestock.dto;

import com.farmabook.farmAbook.livestock.enums.Sex;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record WantedRequestDTO(
        @NotBlank(message = "Kind is required") String kindCode,
        String breedCode,
        Sex sex,
        @NotNull @Min(1) @Max(10000) Integer quantity,
        @DecimalMin("1") @Digits(integer = 8, fraction = 2) BigDecimal maxPrice,
        @DecimalMin("0.1") @Digits(integer = 2, fraction = 1) BigDecimal minMilk,
        @NotNull @Min(5) @Max(500) Short radiusKm,
        @Size(max = 500) String note,
        @NotBlank @Pattern(regexp = "[1-9]\\d{5}", message = "PIN code must have 6 digits") String pincode) {
}
