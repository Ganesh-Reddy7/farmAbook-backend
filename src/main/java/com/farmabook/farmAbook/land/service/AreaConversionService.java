package com.farmabook.farmAbook.land.service;

import com.farmabook.farmAbook.land.enums.AreaUnit;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Component
public class AreaConversionService {

    // Universal, state-independent factors — 1 unit = X acres
    private static final Map<AreaUnit, BigDecimal> FIXED_FACTORS = Map.of(
            AreaUnit.ACRE, BigDecimal.ONE,
            AreaUnit.HECTARE, new BigDecimal("2.47105"),
            AreaUnit.CENT, new BigDecimal("0.01"),
            AreaUnit.GUNTHA, new BigDecimal("0.025"), // 40 guntha to the acre in every state that uses it
            AreaUnit.SQUARE_FEET, new BigDecimal("0.0000229568"),
            AreaUnit.SQUARE_METER, new BigDecimal("0.000247105")
    );

    // Bigha, kanal and marla vary by state — using commonly-cited approximate factors; extend as needed.
    // Keys are states.state_code, which holds the government (LGD) number, not letters such as "UP".
    private static final Map<String, Map<AreaUnit, BigDecimal>> STATE_FACTORS = Map.of(
            "9", Map.of(AreaUnit.BIGHA, new BigDecimal("0.625")),   // Uttar Pradesh
            "8", Map.of(AreaUnit.BIGHA, new BigDecimal("0.3958")),  // Rajasthan
            "19", Map.of(AreaUnit.BIGHA, new BigDecimal("0.3306")), // West Bengal
            "3", Map.of(AreaUnit.KANAL, new BigDecimal("0.125"), AreaUnit.MARLA, new BigDecimal("0.00625")), // Punjab
            "6", Map.of(AreaUnit.KANAL, new BigDecimal("0.125"), AreaUnit.MARLA, new BigDecimal("0.00625"))  // Haryana
    );

    /** Units {@link #toAcres} can convert in this state. */
    public List<AreaUnit> supportedUnits(String stateCode) {
        return Arrays.stream(AreaUnit.values())
                .filter(unit -> toAcres(BigDecimal.ONE, unit, stateCode).areaInAcres != null)
                .toList();
    }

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
        Map<AreaUnit, BigDecimal> factorsForState = stateCode == null ? null : STATE_FACTORS.get(stateCode);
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
