package com.farmabook.farmAbook.booking.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;

public record BookingMoveDTO(
        @NotNull(message = "Day is required") LocalDate day,
        @NotNull(message = "Time is required") LocalTime start) {
}
