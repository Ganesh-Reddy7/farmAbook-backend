package com.farmabook.farmAbook.tractor.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record FuelPurchaseDTO(
        @NotNull @DecimalMin("0.01") @DecimalMax("10000") BigDecimal litres,
        @NotNull @DecimalMin("0.01") @DecimalMax("99999999") BigDecimal cost) {
}
