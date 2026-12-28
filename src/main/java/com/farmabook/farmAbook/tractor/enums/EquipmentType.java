package com.farmabook.farmAbook.tractor.enums;

import lombok.Getter;

import java.math.BigDecimal;

/** With the diesel a tractor of about 45 HP usually needs for it: field work by the acre, the rest by the hour. */
@Getter
public enum EquipmentType {
    CULTIVATOR("3", FuelUnit.ACRE),
    ROTAVATOR("3", FuelUnit.ACRE),
    PLOUGH("3", FuelUnit.ACRE),
    SEED_DRILL("3", FuelUnit.ACRE),
    TRAILER("3", FuelUnit.HOUR),
    HARVESTER("5", FuelUnit.HOUR),
    SPRAYER("2", FuelUnit.HOUR),
    LEVELLER("4", FuelUnit.HOUR),
    OTHER("3", FuelUnit.HOUR);

    private final BigDecimal fuelLitres;
    private final FuelUnit fuelUnit;

    EquipmentType(String fuelLitres, FuelUnit fuelUnit) {
        this.fuelLitres = new BigDecimal(fuelLitres);
        this.fuelUnit = fuelUnit;
    }
}
