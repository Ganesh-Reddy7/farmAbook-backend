package com.farmabook.farmAbook.shop.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalTime;

/** Without {@code deliveryKm} farmers must come to the shop. */
public record ShopRequestDTO(
        @NotBlank @Size(min = 3, max = 150, message = "Name must have 3 to 150 letters") String name,
        @NotBlank @Pattern(regexp = "[6-9]\\d{9}", message = "Phone must have 10 digits") String phone,
        @Size(max = 1000) String about,
        @NotBlank @Pattern(regexp = "[1-9]\\d{5}", message = "PIN code must have 6 digits") String pincode,
        @NotBlank @Size(max = 300) String place,
        @NotNull LocalTime opensAt,
        @NotNull LocalTime closesAt,
        @Min(1) @Max(7) Short closedWeekday,
        @Min(1) @Max(300) Short deliveryKm,
        @DecimalMin("1") @Digits(integer = 8, fraction = 2) BigDecimal deliveryCharge,
        @DecimalMin("1") @Digits(integer = 10, fraction = 2) BigDecimal freeFrom) {
}
