package com.farmabook.farmAbook.storage.dto;

import com.farmabook.farmAbook.common.util.Base64Image;

import jakarta.validation.constraints.DecimalMax;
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

/**
 * Quantities in quintals, prices for one quintal and month. The document is needed the first time, with another
 * licence number and after a rejection.
 */
public record StorageRequestDTO(
        @NotBlank(message = "Kind is required") String typeCode,
        @NotBlank @Size(min = 3, max = 150, message = "Name must have 3 to 150 letters") String name,
        @NotBlank @Pattern(regexp = "[6-9]\\d{9}", message = "Phone must have 10 digits") String phone,
        @Size(max = 1000) String about,
        @NotBlank(message = "Goods are required") @Size(max = 300) String goods,
        @NotBlank @Pattern(regexp = "[1-9]\\d{5}", message = "PIN code must have 6 digits") String pincode,
        @NotBlank @Size(max = 300) String place,
        @NotNull @DecimalMin("1") @Digits(integer = 8, fraction = 2) BigDecimal capacity,
        @NotNull @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal price,
        @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal handling,
        @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal minQuantity,
        @NotNull @Min(1) @Max(24) Short minMonths,
        @DecimalMin("-40") @DecimalMax("40") @Digits(integer = 2, fraction = 1) BigDecimal temperatureLow,
        @DecimalMin("-40") @DecimalMax("40") @Digits(integer = 2, fraction = 1) BigDecimal temperatureHigh,
        boolean insured,
        boolean givesReceipt,
        @NotNull LocalTime opensAt,
        @NotNull LocalTime closesAt,
        @Min(1) @Max(7) Short closedWeekday,
        @NotBlank(message = "Licence number is required") @Size(max = 60) String licenceNumber,
        @Size(max = Base64Image.MAX_LENGTH, message = "The picture is too large") String document) {
}
