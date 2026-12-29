package com.farmabook.farmAbook.weather.dto;

import com.farmabook.farmAbook.weather.enums.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Weather of one place with what it means for the farm. Times are Indian time, temperatures in Celsius, rain in
 * millimetres and wind in km/h.
 *
 * @param places    where the farmer lives and has land
 * @param updatedAt when the forecast was loaded
 * @param hours     from the present hour on
 * @param days      from today on
 * @param pastDays  the days before today, the oldest first
 * @param nextRain  the next hours with likely rain, or null when none is seen in two days
 * @param dryDays   days from today until the first day with likely rain; all days when there is none
 */
public record WeatherDTO(Place place, List<Place> places, LocalDateTime updatedAt, Now now, List<Hour> hours,
                         List<Day> days, List<PastDay> pastDays, Rain nextRain, int dryDays, List<Warning> warnings,
                         List<Work> works, Water water, List<Plan> plans) {

    public enum PlaceKind { HOME, LAND, OTHER }

    /** @param subDistrictId null when only the district is known. Some mandals have the ID of a district. */
    public record Place(UUID subDistrictId, UUID districtId, String name, String district, PlaceKind kind) {
    }

    /** @param windDirection where the wind comes from, in degrees */
    public record Now(double temperature, double feelsLike, int humidity, double rain, int cloud, double wind,
                      double gust, int windDirection, Sky sky, boolean day) {
    }

    public record Hour(LocalDateTime time, double temperature, int humidity, int rainChance, double rain, int cloud,
                       double wind, double gust, Sky sky, boolean day) {
    }

    public record Day(LocalDate date, Sky sky, double min, double max, int rainChance, double rain, double wind,
                      double gust, LocalDateTime sunrise, LocalDateTime sunset, double uv) {
    }

    public record PastDay(LocalDate date, double rain) {
    }

    public record Rain(LocalDateTime from, LocalDateTime until, double amount) {
    }

    /** @param value the highest rain, gust or heat, or the lowest temperature */
    public record Warning(WarningKind kind, LocalDate date, double value) {
    }

    /**
     * @param from    start of the longest good time of the day, or null when there is none
     * @param blocker what prevents it when there is none
     */
    public record Work(LocalDate date, FarmWork work, LocalDateTime from, LocalDateTime until, WorkBlocker blocker) {
    }

    /**
     * @param used about what crops and soil lost in the last seven days
     * @param next what is likely to fall within three days
     */
    public record Water(WaterState state, double rain, double used, double next) {
    }

    public enum PlanKind { HARVEST, JOB }

    /**
     * Something the farmer planned within the forecast.
     *
     * @param name   the crop, or the kind of work
     * @param client of a job, else null
     * @param rainOn a day with likely rain that disturbs it, or null
     */
    public record Plan(PlanKind kind, String name, String client, LocalDateTime time, LocalDate rainOn) {
    }
}
