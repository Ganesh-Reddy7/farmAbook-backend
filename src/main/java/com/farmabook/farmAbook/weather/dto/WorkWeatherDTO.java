package com.farmabook.farmAbook.weather.dto;

import com.farmabook.farmAbook.booking.enums.WeatherRule;
import com.farmabook.farmAbook.weather.enums.WorkRisk;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * Weather that disturbs a work at some times of the day. Only advice, nothing is refused because of it.
 *
 * @param rule   what disturbs the work, or null when the weather does not matter
 * @param until  the last day of the forecast, or null without a rule
 * @param risks  the times with a problem, one for each; the others are good
 */
public record WorkWeatherDTO(WeatherRule rule, LocalDate until, List<Risk> risks) {

    /**
     * @param from  when the rain begins, or null for everything else
     * @param value millimetres of rain, km/h of wind, degrees or percent of humidity
     * @param sure  false for far days, on which forecasts are often wrong
     */
    public record Risk(LocalDate day, LocalTime start, LocalTime end, WorkRisk kind, LocalDateTime from, double value,
                       boolean sure) {
    }
}
