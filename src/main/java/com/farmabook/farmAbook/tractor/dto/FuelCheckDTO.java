package com.farmabook.farmAbook.tractor.dto;

import com.farmabook.farmAbook.tractor.enums.FuelCheckKind;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** @param litres what is left now, or what was used or lost beyond the estimate */
public record FuelCheckDTO(
        @NotNull Long tractorId, @NotNull FuelCheckKind kind,
        @NotNull @DecimalMin("0") @DecimalMax("1000") BigDecimal litres) {
}
