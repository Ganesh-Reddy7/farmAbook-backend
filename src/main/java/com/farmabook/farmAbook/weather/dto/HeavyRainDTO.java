package com.farmabook.farmAbook.weather.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Heavy rain that is still to come today or tomorrow.
 *
 * @param from   the first hour with likely rain on that day
 * @param amount millimetres still to come on that day
 */
public record HeavyRainDTO(LocalDate date, LocalDateTime from, double amount) {
}
