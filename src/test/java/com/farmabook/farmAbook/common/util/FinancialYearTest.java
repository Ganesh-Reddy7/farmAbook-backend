package com.farmabook.farmAbook.common.util;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class FinancialYearTest {

    @Test
    void runsFromAprilToMarch() {
        assertThat(FinancialYear.of(LocalDate.of(2026, 3, 31))).isEqualTo(new FinancialYear(2025));
        assertThat(FinancialYear.of(LocalDate.of(2026, 4, 1))).isEqualTo(new FinancialYear(2026));
        assertThat(new FinancialYear(2026).start()).isEqualTo(LocalDate.of(2026, 4, 1));
        assertThat(new FinancialYear(2026).end()).isEqualTo(LocalDate.of(2027, 3, 31));
    }
}
