package com.farmabook.farmAbook.land.service;

import com.farmabook.farmAbook.land.enums.AreaUnit;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

@Component
public class AreaConversionService {

    // Universal, state-independent factors — 1 unit = X acres
    private static final Map<AreaUnit, BigDecimal> FIXED_FACTORS = Map.of(
            AreaUnit.ACRE, BigDecimal.ONE,
            AreaUnit.HECTARE, new BigDecimal("2.47105"),
            AreaUnit.CENT, new BigDecimal("0.01"),
            AreaUnit.SQUARE_FEET, new BigDecimal("0.0000229568"),
            AreaUnit.SQUARE_METER, new BigDecimal("0.000247105")
    );

    // State-dependent units (Bigha/Kanal/Marla/Guntha vary by state) —
    // using commonly-cited approximate factors per state code; extend as needed.
    // Falls back to a documented average if the state isn't in this map — flagged via the boolean return.
    private static final Map<String, Map<AreaUnit, BigDecimal>> STATE_FACTORS = Map.of(
            "UP", Map.of(AreaUnit.BIGHA, new BigDecimal("0.625")),
            "RJ", Map.of(AreaUnit.BIGHA, new BigDecimal("0.3958")),
            "WB", Map.of(AreaUnit.BIGHA, new BigDecimal("0.3306")),
            "PB", Map.of(AreaUnit.KANAL, new BigDecimal("0.125"), AreaUnit.MARLA, new BigDecimal("0.00625")),
            "HR", Map.of(AreaUnit.KANAL, new BigDecimal("0.125"), AreaUnit.MARLA, new BigDecimal("0.00625")),
            "KA", Map.of(AreaUnit.GUNTHA, new BigDecimal("0.025")),
            "MH", Map.of(AreaUnit.GUNTHA, new BigDecimal("0.025"))
    );

    public static class ConversionResult {
        public final BigDecimal areaInAcres;
        public final boolean usedStateSpecificFactor;

        public ConversionResult(BigDecimal areaInAcres, boolean usedStateSpecificFactor) {
            this.areaInAcres = areaInAcres;
            this.usedStateSpecificFactor = usedStateSpecificFactor;
        }
    }

    public ConversionResult toAcres(BigDecimal area, AreaUnit unit, String stateCode) {
        if (FIXED_FACTORS.containsKey(unit)) {
            return new ConversionResult(
                    area.multiply(FIXED_FACTORS.get(unit)).setScale(4, RoundingMode.HALF_UP),
                    true
            );
        }

        // State-dependent unit — look up by state code
        Map<AreaUnit, BigDecimal> factorsForState = STATE_FACTORS.get(stateCode);
        if (factorsForState != null && factorsForState.containsKey(unit)) {
            return new ConversionResult(
                    area.multiply(factorsForState.get(unit)).setScale(4, RoundingMode.HALF_UP),
                    true
            );
        }

        // Unknown state/unit combination — cannot convert reliably
        return new ConversionResult(null, false);
    }
}
