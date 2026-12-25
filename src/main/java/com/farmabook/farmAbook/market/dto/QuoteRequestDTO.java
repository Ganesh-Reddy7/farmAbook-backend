package com.farmabook.farmAbook.market.dto;

import com.farmabook.farmAbook.market.enums.QualityGrade;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

/** A bulk purchase: this much of a crop from anywhere in a region. */
public record QuoteRequestDTO(
        @NotNull(message = "Crop is required") UUID cropId,
        @NotNull(message = "State is required") UUID stateId,
        UUID districtId,
        QualityGrade minGrade,
        @NotNull(message = "Quantity is required") @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal quantity) {
}
