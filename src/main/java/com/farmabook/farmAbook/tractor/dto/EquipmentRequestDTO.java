package com.farmabook.farmAbook.tractor.dto;

import com.farmabook.farmAbook.tractor.enums.EquipmentType;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/** The name is needed for the type OTHER only. */
public record EquipmentRequestDTO(
        @NotNull EquipmentType type,
        @Size(max = 100) String name,
        @PastOrPresent LocalDate purchaseDate,
        @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal purchaseCost) {
}
