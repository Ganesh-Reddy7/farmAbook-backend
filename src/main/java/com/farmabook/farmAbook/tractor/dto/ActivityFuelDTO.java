package com.farmabook.farmAbook.tractor.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;

import java.math.BigDecimal;

/** Without litres the diesel of the return is cleared. */
public record ActivityFuelDTO(@DecimalMin("0.01") @DecimalMax("1000") BigDecimal litres) {
}
