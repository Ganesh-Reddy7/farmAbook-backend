package com.farmabook.farmAbook.ai.service;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class PeriodReaderTest {

    /** A Monday. */
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 28);

    private final PeriodReader reader = new PeriodReader();

    @ParameterizedTest
    @CsvSource({
            "What did I spend today?, 2026-12-28, 2026-12-28", "నిన్న ఎంత ఖర్చు?, 2026-12-27, 2026-12-27",
            "Spending this week, 2026-12-28, 2027-01-03", "पिछले हफ्ते का खर्च, 2026-12-21, 2026-12-27",
            "What did I spend last month?, 2026-11-01, 2026-11-30", "ఈ నెల ఖర్చు ఎంత?, 2026-12-01, 2026-12-31",
            "పోయిన నెలలో ఎంత ఖర్చు?, 2026-11-01, 2026-11-30", "इस महीने कितना खर्च, 2026-12-01, 2026-12-31",
            "Profit of the last 3 months, 2026-09-29, 2026-12-28", "గత 10 రోజుల్లో ఖర్చు, 2026-12-19, 2026-12-28",
            "Spent in June, 2026-06-01, 2026-06-30", "జూన్‌లో ఎంత ఖర్చు?, 2026-06-01, 2026-06-30",
            "जून में कितना खर्च, 2026-06-01, 2026-06-30", "Spent in March, 2026-03-01, 2026-03-31",
            "Spent in May, 2026-05-01, 2026-05-31", "మే నెలలో ఖర్చు, 2026-05-01, 2026-05-31",
            "June 2025 spending, 2025-06-01, 2025-06-30", "Spending in February 2025-26, 2026-02-01, 2026-02-28",
            "From June to August, 2026-06-01, 2026-08-31", "From November to February, 2025-11-01, 2026-02-28",
            "June to August 2024, 2024-06-01, 2024-08-31",
    })
    void findsDaysWeeksAndMonths(String question, LocalDate from, LocalDate to) {
        assertThat(reader.find(question, TODAY, false)).isEqualTo(new DateRange(from, to));
    }

    @ParameterizedTest
    @ValueSource(strings = {"What is my profit?", "Profit last year", "Profit in 2024-25", "How may I see my profit?",
            "आज तक का मुनाफा", "ఈ రోజు వరకు లాభం", "నా పంట మేలు చేసిందా?", "Profit until today"})
    void leavesTheRestToTheYear(String question) {
        assertThat(reader.find(question, TODAY, false)).isNull();
    }

    @org.junit.jupiter.api.Test
    void aMonthOfLastYear() {
        assertThat(reader.find("June last year", TODAY, true).from()).isEqualTo("2025-06-01");
        assertThat(reader.find("February last year", TODAY, true).from()).isEqualTo("2026-02-01");
    }
}
