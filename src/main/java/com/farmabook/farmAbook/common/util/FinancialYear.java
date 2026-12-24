package com.farmabook.farmAbook.common.util;

import java.time.LocalDate;
import java.time.Month;
import java.util.List;

/** Indian financial year: April 1 of startYear to March 31 of the next year. */
public record FinancialYear(int startYear) {

    /** Month numbers in financial-year order: April (4) to March (3). */
    public static final List<Integer> MONTHS = List.of(4, 5, 6, 7, 8, 9, 10, 11, 12, 1, 2, 3);

    public static FinancialYear of(LocalDate date) {
        return new FinancialYear(date.getMonth().compareTo(Month.APRIL) >= 0 ? date.getYear() : date.getYear() - 1);
    }

    public LocalDate start() {
        return LocalDate.of(startYear, Month.APRIL, 1);
    }

    public LocalDate end() {
        return LocalDate.of(startYear + 1, Month.MARCH, 31);
    }
}
