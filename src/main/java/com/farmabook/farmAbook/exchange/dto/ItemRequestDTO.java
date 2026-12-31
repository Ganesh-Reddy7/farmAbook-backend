package com.farmabook.farmAbook.exchange.dto;

import com.farmabook.farmAbook.exchange.enums.ItemCondition;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Prices are for one piece, the rent also for one day. At least one of the two is needed. */
public record ItemRequestDTO(
        @NotBlank(message = "Kind is required") String kindCode,
        @NotBlank @Size(min = 3, max = 100, message = "Name must have 3 to 100 letters") String title,
        @Size(max = 1000) String description,
        @NotNull(message = "Condition is required") ItemCondition condition,
        @Min(1950) Short boughtYear,
        @NotNull @Min(1) @Max(10000) Integer quantity,
        @NotBlank @Pattern(regexp = "[1-9]\\d{5}", message = "PIN code must have 6 digits") String pincode,
        @NotBlank @Size(max = 300) String place,
        @DecimalMin("1") @Digits(integer = 8, fraction = 2) BigDecimal rentPrice,
        @DecimalMin("1") @Digits(integer = 8, fraction = 2) BigDecimal deposit,
        @DecimalMin("1") @Digits(integer = 8, fraction = 2) BigDecimal salePrice,
        boolean negotiable) {
}
