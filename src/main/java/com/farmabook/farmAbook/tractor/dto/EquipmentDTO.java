package com.farmabook.farmAbook.tractor.dto;

import com.farmabook.farmAbook.tractor.enums.EquipmentType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Equipment with its totals of all years. Expenses are only those entered for the equipment itself: the diesel of the
 * tractor is not divided. Fuel cost is what the farmer noted for single jobs (fuelJobs of them). Rentals are the jobs without a tractor.
 */
public record EquipmentDTO(
        UUID id, EquipmentType type, String name, LocalDate purchaseDate, BigDecimal purchaseCost,
        long jobs, long rentals, BigDecimal acres,
        BigDecimal returns, BigDecimal received, BigDecimal balance, BigDecimal expenses,
        long fuelJobs, BigDecimal fuelCost) {
}
