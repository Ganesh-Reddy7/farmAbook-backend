package com.farmabook.farmAbook.weather.service;

import com.farmabook.farmAbook.booking.enums.WeatherRule;
import com.farmabook.farmAbook.weather.dto.WeatherDTO.Hour;
import com.farmabook.farmAbook.weather.dto.WorkWeatherDTO.Risk;
import com.farmabook.farmAbook.weather.enums.FarmWork;
import com.farmabook.farmAbook.weather.enums.Sky;
import com.farmabook.farmAbook.weather.enums.WorkBlocker;
import com.farmabook.farmAbook.weather.enums.WorkRisk;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.function.ToDoubleFunction;

/** Whether the weather disturbs booked work. Spraying, harvest and field work have the limits of {@link FarmAdvisor}. */
final class WorkAdvisor {

    /** Forecasts for later days are often wrong. */
    private static final int SURE_DAYS = 5;

    /** Rain in one hour that stops work which a little rain does not. */
    private static final double HARD_RAIN = 4;
    private static final double GREAT_HEAT = 40;

    private WorkAdvisor() {
    }

    /**
     * @param people whether the work is done by hand in the open
     * @return the most important problem, or empty when the weather is good enough or not known
     */
    static Optional<Risk> riskOf(Forecast forecast, WeatherRule rule, boolean people, LocalDate day, LocalTime start,
                                 LocalTime end, LocalDateTime now) {
        LocalDateTime from = day.atTime(start).withMinute(0), until = day.atTime(end);
        List<Hour> hours = forecast.hoursBetween(from, until).stream()
                .filter(h -> h.time().plusHours(1).isAfter(now)).toList();
        if (hours.isEmpty()) return Optional.empty();
        WorkRisk kind = null;
        for (WorkRisk risk : WorkRisk.values()) {
            long bad = hours.stream().filter(h -> isBad(forecast, h, rule, people, risk)).count();
            // A damp or windy hour can be waited for, rain cannot
            boolean passes = risk == WorkRisk.WIND || risk == WorkRisk.HEAT || risk == WorkRisk.HUMID;
            if (passes ? bad * 2 >= hours.size() : bad > 0) {
                kind = risk;
                break;
            }
        }
        if (kind == null) return Optional.empty();
        LocalDateTime rainFrom = null;
        double value = switch (kind) {
            case WIND -> max(hours, h -> Math.max(h.wind(), h.gust()));
            case HEAT -> max(hours, Hour::temperature);
            case HUMID -> max(hours, h -> h.humidity());
            case WET_SOIL -> Forecast.rainOf(forecast.hoursBetween(from.minusHours(24), from));
            default -> {
                List<Hour> wet = forecast.hoursBetween(from.minusHours(hoursBefore(rule)), until.plusHours(hoursAfter(rule)))
                        .stream().filter(h -> h.rain() >= 0.2 || h.rainChance() >= Forecast.LIKELY).toList();
                if (!wet.isEmpty()) rainFrom = wet.get(0).time();
                yield Forecast.rainOf(wet);
            }
        };
        return Optional.of(new Risk(day, start, end, kind, rainFrom, FarmAdvisor.tenth(value),
                !day.isAfter(now.toLocalDate().plusDays(SURE_DAYS))));
    }

    /** As FarmAdvisor looks at the hours around the work. */
    private static int hoursBefore(WeatherRule rule) {
        return rule == WeatherRule.HARVEST ? 6 : 0;
    }

    private static int hoursAfter(WeatherRule rule) {
        return switch (rule) {
            case SPRAYING -> 3;
            case HARVEST -> 2;
            default -> 0;
        };
    }

    private static boolean isBad(Forecast forecast, Hour hour, WeatherRule rule, boolean people, WorkRisk risk) {
        boolean likely = hour.rainChance() >= Forecast.LIKELY;
        return switch (risk) {
            case STORM -> hour.sky() == Sky.STORM && likely;
            case HEAVY_RAIN -> hour.rain() >= HARD_RAIN && likely;
            case RAIN -> switch (rule) {
                case SPRAYING, HARVEST, SOIL -> blocks(forecast, hour, rule, WorkBlocker.RAIN);
                case PLANTING, MACHINE -> false;
                case FLYING, GOODS, OUTDOOR -> hour.rain() >= 0.3 || hour.rainChance() >= 60;
            };
            case WET_SOIL -> rule == WeatherRule.SOIL && blocks(forecast, hour, rule, WorkBlocker.WET_SOIL);
            case WIND -> rule == WeatherRule.FLYING ? hour.wind() > 20 || hour.gust() > 40
                    : rule == WeatherRule.SPRAYING && blocks(forecast, hour, rule, WorkBlocker.WIND);
            case HEAT -> people && hour.temperature() >= GREAT_HEAT
                    || (rule == WeatherRule.SPRAYING || rule == WeatherRule.SOIL)
                    && blocks(forecast, hour, rule, WorkBlocker.HEAT);
            case HUMID -> rule == WeatherRule.HARVEST && blocks(forecast, hour, rule, WorkBlocker.HUMID);
        };
    }

    private static boolean blocks(Forecast forecast, Hour hour, WeatherRule rule, WorkBlocker blocker) {
        FarmWork work = switch (rule) {
            case SPRAYING -> FarmWork.SPRAYING;
            case HARVEST -> FarmWork.HARVEST;
            default -> FarmWork.PLOUGHING;
        };
        return FarmAdvisor.blockerOf(forecast, hour, work).filter(blocker::equals).isPresent();
    }

    private static double max(List<Hour> hours, ToDoubleFunction<Hour> value) {
        return hours.stream().mapToDouble(value).max().orElse(0);
    }
}
