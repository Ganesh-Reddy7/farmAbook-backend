package com.farmabook.farmAbook.weather.service;

import com.farmabook.farmAbook.weather.dto.WeatherDTO.Day;
import com.farmabook.farmAbook.weather.dto.WeatherDTO.Hour;
import com.farmabook.farmAbook.weather.dto.WeatherDTO.Now;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * A loaded forecast, with the last week.
 *
 * @param used water that crops and soil lose on a day
 */
record Forecast(LocalDateTime loadedAt, Now now, List<Hour> hours, List<Day> days, Map<LocalDate, Double> used) {

    /** Smaller chances are more often dry than not. */
    static final int LIKELY = 50;

    List<Day> daysFrom(LocalDate first) {
        return days.stream().filter(d -> !d.date().isBefore(first)).toList();
    }

    /** Hours that start in this time. */
    List<Hour> hoursBetween(LocalDateTime from, LocalDateTime until) {
        return hours.stream().filter(h -> !h.time().isBefore(from) && h.time().isBefore(until)).toList();
    }

    /** Rain that people notice. */
    static boolean isRainy(Day day) {
        return day.rain() >= 1 && day.rainChance() >= LIKELY;
    }

    static double rainOf(List<Hour> hours) {
        return hours.stream().mapToDouble(Hour::rain).sum();
    }

    static int chanceOf(List<Hour> hours) {
        return hours.stream().mapToInt(Hour::rainChance).max().orElse(0);
    }
}
