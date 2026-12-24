package com.farmabook.farmAbook.market.dto;

import com.farmabook.farmAbook.market.enums.QualityGrade;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record ListingRequestDTO(
        @NotNull(message = "Crop is required") UUID cropId,
        @Size(max = 100) String variety,
        @NotNull(message = "Quantity is required") @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal quantity,
        @NotNull(message = "Smallest order is required") @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal minOrderQuantity,
        @NotNull(message = "Price is required") @DecimalMin("1") @Digits(integer = 8, fraction = 2) BigDecimal price,
        boolean negotiable,
        @NotNull(message = "Quality is required") QualityGrade grade,
        @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 1) BigDecimal moisture,
        boolean organic,
        @PastOrPresent(message = "Harvest date cannot be in the future") LocalDate harvestDate,
        @NotNull(message = "Pickup date is required") LocalDate availableFrom,
        @Size(max = 1000) String description,
        /* Where the crop is. The farmer's own village when left out. */
        UUID villageId) {
}
