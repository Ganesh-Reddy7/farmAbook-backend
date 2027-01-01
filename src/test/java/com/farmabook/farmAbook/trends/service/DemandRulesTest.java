package com.farmabook.farmAbook.trends.service;

import com.farmabook.farmAbook.trends.enums.DemandLevel;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class DemandRulesTest {

    @ParameterizedTest
    @CsvSource({
            // price, change, msp, share, before, level, reasons
            ",,,,, UNKNOWN, ''",
            "2000,,,,, UNKNOWN, ''",
            ",,, 40, 10, UNKNOWN, MORE_SOWN",
            "2000, 5,,,, HIGH, PRICE_UP",
            "2000, 4.9,,,, STEADY, PRICE_SAME",
            "2000, -5,,,, LOW, PRICE_DOWN",
            "2000,, 2441,,, LOW, BELOW_MSP",
            "2441,, 2441,,, STEADY, NEAR_MSP",
            "2700,, 2441,,, HIGH, ABOVE_MSP",
            // A price that recovers, but is still below the support price
            "2000, 8, 2441,,, STEADY, PRICE_UP BELOW_MSP",
            // Everybody sows it, so a good price may not last
            "2000, 8,, 20, 10, STEADY, PRICE_UP MORE_SOWN",
            "2000, 0,, 10, 20, HIGH, PRICE_SAME LESS_SOWN",
            // Too small a move: 2 points, or 4 points of 40
            "2000, 0,, 4, 2, STEADY, PRICE_SAME",
            "2000, 0,, 44, 40, STEADY, PRICE_SAME"})
    void levelAndReasons(BigDecimal price, BigDecimal change, BigDecimal msp, BigDecimal share, BigDecimal before,
                         DemandLevel level, String reasons) {
        var demand = DemandRules.of(price, change, msp, share, before);
        assertThat(demand.level()).isEqualTo(level);
        assertThat(demand.reasons().stream().map(Enum::name).collect(Collectors.joining(" "))).isEqualTo(reasons);
    }
}
