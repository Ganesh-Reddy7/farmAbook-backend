package com.farmabook.farmAbook.weather.service;

import com.farmabook.farmAbook.weather.dto.HeavyRainDTO;
import com.farmabook.farmAbook.weather.dto.WeatherDTO.*;
import com.farmabook.farmAbook.weather.enums.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.ToDoubleFunction;

/** What a forecast means for the farm. Fixed rules with usual limits, no AI. */
final class FarmAdvisor {

    private static final int WORK_DAYS = 3;
    private static final int WARNING_DAYS = 7;
    /** One good hour is too short to start. */
    private static final int SHORTEST_WORK = 2;

    /** From here the weather service of India calls the rain of a day heavy. */
    private static final double HEAVY_RAIN = 64.5;

    private FarmAdvisor() {
    }

    /** The longest good time of each work, for today and the next days. */
    static List<Work> works(Forecast forecast, LocalDateTime now) {
        List<Work> works = new ArrayList<>();
        for (Day day : forecast.daysFrom(now.toLocalDate()).stream().limit(WORK_DAYS).toList()) {
            for (FarmWork work : FarmWork.values()) {
                works.add(workOn(forecast, day, work, now));
            }
        }
        return works;
    }

    private static Work workOn(Forecast forecast, Day day, FarmWork work, LocalDateTime now) {
        LocalDateTime start = work == FarmWork.HARVEST ? day.date().atTime(9, 0) : fullHour(day.sunrise());
        LocalDateTime end = work == FarmWork.HARVEST ? day.date().atTime(18, 0)
                // An hour counts when at least half of it is light
                : day.sunset().minusMinutes(29);
        List<Hour> hours = forecast.hoursBetween(start, end).stream()
                .filter(h -> h.time().plusHours(1).isAfter(now)).toList();
        Map<WorkBlocker, Integer> blockers = new EnumMap<>(WorkBlocker.class);
        LocalDateTime from = null, bestFrom = null;
        int length = 0, best = 0;
        for (Hour hour : hours) {
            Optional<WorkBlocker> blocker = blockerOf(forecast, hour, work);
            if (blocker.isPresent()) {
                blockers.merge(blocker.get(), 1, Integer::sum);
                length = 0;
                continue;
            }
            if (length++ == 0) from = hour.time();
            if (length > best) {
                best = length;
                bestFrom = from;
            }
        }
        if (best >= SHORTEST_WORK) return new Work(day.date(), work, bestFrom, bestFrom.plusHours(best), null);
        WorkBlocker most = blockers.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey)
                .orElse(WorkBlocker.LATE);
        return new Work(day.date(), work, null, null, most);
    }

    private static LocalDateTime fullHour(LocalDateTime time) {
        LocalDateTime hour = time.withMinute(0).withSecond(0);
        return hour.isBefore(time) ? hour.plusHours(1) : hour;
    }

    private static Optional<WorkBlocker> blockerOf(Forecast forecast, Hour hour, FarmWork work) {
        LocalDateTime t = hour.time();
        return Optional.ofNullable(switch (work) {
            case SPRAYING -> {
                // Rain within four hours washes it off, wind carries it away and heat dries it on the way
                List<Hour> next = forecast.hoursBetween(t, t.plusHours(4));
                yield Forecast.rainOf(next) >= 0.5 || Forecast.chanceOf(next) >= Forecast.LIKELY ? WorkBlocker.RAIN
                        : hour.wind() > 15 || hour.gust() > 35 ? WorkBlocker.WIND
                        : hour.temperature() > 35 ? WorkBlocker.HEAT : null;
            }
            case HARVEST -> {
                List<Hour> next = forecast.hoursBetween(t, t.plusHours(3));
                yield Forecast.rainOf(forecast.hoursBetween(t.minusHours(6), t.plusHours(3))) >= 0.5
                        || Forecast.chanceOf(next) >= Forecast.LIKELY ? WorkBlocker.RAIN
                        : hour.humidity() > 75 ? WorkBlocker.HUMID : null;
            }
            case PLOUGHING -> hour.rain() >= 0.3 || hour.rainChance() >= 60 ? WorkBlocker.RAIN
                    : Forecast.rainOf(forecast.hoursBetween(t.minusHours(24), t)) >= 15 ? WorkBlocker.WET_SOIL
                    : hour.temperature() > 42 ? WorkBlocker.HEAT : null;
        });
    }

    /** At most one of each kind, on its worst day. Heavy rain is counted as the weather service of India does. */
    static List<Warning> warnings(Forecast forecast, LocalDate today) {
        List<Day> days = forecast.daysFrom(today).stream().limit(WARNING_DAYS).toList();
        List<Warning> warnings = new ArrayList<>();
        worst(days.stream().filter(d -> d.rain() >= HEAVY_RAIN && d.rainChance() >= Forecast.LIKELY).toList(), Day::rain)
                .ifPresent(d -> warnings.add(new Warning(WarningKind.HEAVY_RAIN, d.date(), d.rain())));
        days.stream().filter(d -> d.sky() == Sky.STORM && d.rainChance() >= Forecast.LIKELY).findFirst()
                .ifPresent(d -> warnings.add(new Warning(WarningKind.STORM, d.date(), d.rain())));
        worst(days.stream().filter(d -> d.gust() >= 60).toList(), Day::gust)
                .ifPresent(d -> warnings.add(new Warning(WarningKind.WIND, d.date(), d.gust())));
        worst(days.stream().filter(d -> d.max() >= 40).toList(), Day::max)
                .ifPresent(d -> warnings.add(new Warning(WarningKind.HEAT, d.date(), d.max())));
        worst(days.stream().filter(d -> d.min() <= 8).toList(), d -> -d.min())
                .ifPresent(d -> warnings.add(new Warning(WarningKind.COLD, d.date(), d.min())));
        return warnings;
    }

    /** Null when no heavy rain is likely in the rest of today or tomorrow. */
    static HeavyRainDTO heavyRain(Forecast forecast, LocalDateTime now) {
        LocalDateTime start = now.withMinute(0).withSecond(0).withNano(0);
        for (LocalDate day : List.of(now.toLocalDate(), now.toLocalDate().plusDays(1))) {
            List<Hour> wet = forecast.hoursBetween(start, day.plusDays(1).atStartOfDay()).stream()
                    .filter(h -> h.time().toLocalDate().equals(day) && h.rain() >= 0.2).toList();
            double amount = Forecast.rainOf(wet);
            if (amount >= HEAVY_RAIN && Forecast.chanceOf(wet) >= Forecast.LIKELY) {
                return new HeavyRainDTO(day, wet.get(0).time(), tenth(amount));
            }
        }
        return null;
    }

    private static Optional<Day> worst(List<Day> days, ToDoubleFunction<Day> by) {
        return days.stream().max(Comparator.comparingDouble(by));
    }

    static Water water(Forecast forecast, LocalDate today) {
        List<Day> past = forecast.days().stream().filter(d -> d.date().isBefore(today)).toList();
        double rain = past.stream().mapToDouble(Day::rain).sum();
        double used = past.stream().mapToDouble(d -> forecast.used().getOrDefault(d.date(), 0.0)).sum();
        double next = forecast.daysFrom(today).stream().limit(3).filter(Forecast::isRainy).mapToDouble(Day::rain).sum();
        WaterState state = next >= 10 ? WaterState.RAIN_COMING : rain >= used * 0.8 ? WaterState.ENOUGH : WaterState.DRY;
        return new Water(state, tenth(rain), tenth(used), tenth(next));
    }

    /** The next time with likely rain, until it stops for longer than an hour. Null when there is none in two days. */
    static Rain nextRain(Forecast forecast, LocalDateTime now) {
        LocalDateTime from = null, until = null;
        double amount = 0;
        for (Hour hour : forecast.hoursBetween(now.withMinute(0).withSecond(0).withNano(0), now.plusHours(48))) {
            boolean wet = hour.rain() >= 0.2 && hour.rainChance() >= Forecast.LIKELY;
            if (from != null && !wet && !hour.time().isBefore(until.plusHours(1))) break;
            if (!wet) continue;
            if (from == null) from = hour.time();
            until = hour.time().plusHours(1);
            amount += hour.rain();
        }
        return from == null ? null : new Rain(from, until, tenth(amount));
    }

    static int dryDays(Forecast forecast, LocalDate today) {
        return (int) forecast.daysFrom(today).stream().takeWhile(d -> !Forecast.isRainy(d)).count();
    }

    /** Rain on the day of the harvest or next to it is bad for the crop. */
    static LocalDate rainAtHarvest(Forecast forecast, LocalDate harvest, LocalDate today) {
        return forecast.daysFrom(today).stream().filter(Forecast::isRainy).map(Day::date)
                .filter(d -> !d.isBefore(harvest.minusDays(1)) && !d.isAfter(harvest.plusDays(1))).findFirst().orElse(null);
    }

    static LocalDate rainAtJob(Forecast forecast, LocalDateTime start) {
        List<Hour> hours = forecast.hoursBetween(start.withMinute(0), start.plusHours(4));
        return Forecast.chanceOf(hours) >= Forecast.LIKELY && Forecast.rainOf(hours) >= 0.5 ? start.toLocalDate() : null;
    }

    static double tenth(double value) {
        return Math.round(value * 10) / 10.0;
    }
}
