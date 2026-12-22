package com.farmabook.farmAbook.land.service;

import com.farmabook.farmAbook.land.enums.AreaUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static com.farmabook.farmAbook.land.enums.AreaUnit.*;
import static org.assertj.core.api.Assertions.assertThat;

/** State codes are the numbers stored in states.state_code. */
class AreaConversionServiceTest {

    private final AreaConversionService service = new AreaConversionService();

    @ParameterizedTest
    @CsvSource({
            "29, GUNTHA, 40, 1.0000",  // Karnataka
            "36, GUNTHA, 20, 0.5000",  // Telangana
            "9, BIGHA, 2, 1.2500",     // Uttar Pradesh
            "8, BIGHA, 10, 3.9580",    // Rajasthan
            "19, BIGHA, 10, 3.3060",   // West Bengal
            "3, KANAL, 8, 1.0000",     // Punjab
            "6, MARLA, 160, 1.0000",   // Haryana
            "36, HECTARE, 1, 2.4711",
    })
    void convertsToAcres(String stateCode, AreaUnit unit, BigDecimal area, BigDecimal acres) {
        assertThat(service.toAcres(area, unit, stateCode).areaInAcres).isEqualByComparingTo(acres);
    }

    @Test
    void doesNotGuessAUnitTheStateHasNoFactorFor() {
        assertThat(service.toAcres(BigDecimal.ONE, BIGHA, "36").areaInAcres).isNull();
        assertThat(service.toAcres(BigDecimal.ONE, BIGHA, null).areaInAcres).isNull();
    }

    @Test
    void listsOnlyUnitsItCanConvert() {
        assertThat(service.supportedUnits("36"))
                .containsExactly(ACRE, HECTARE, GUNTHA, CENT, SQUARE_FEET, SQUARE_METER);
        assertThat(service.supportedUnits("3")).contains(KANAL, MARLA).doesNotContain(BIGHA);
        assertThat(service.supportedUnits("9")).contains(BIGHA).doesNotContain(KANAL);
    }
}
