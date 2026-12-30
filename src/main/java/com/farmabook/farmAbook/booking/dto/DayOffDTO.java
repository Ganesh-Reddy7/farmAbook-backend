package com.farmabook.farmAbook.booking.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record DayOffDTO(@NotNull(message = "Day is required") LocalDate day, boolean off) {
}
