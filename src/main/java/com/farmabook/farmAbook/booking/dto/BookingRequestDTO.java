package com.farmabook.farmAbook.booking.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Workers are booked with their number and the days in a row, everything else with a quantity. Transport needs a trip;
 * without a quantity its km are estimated.
 */
public record BookingRequestDTO(
        @NotNull(message = "Provider is required") UUID offeringId,
        @NotBlank(message = "Work is required") String workCode,
        @DecimalMin("0.01") @Digits(integer = 6, fraction = 2) BigDecimal quantity,
        @Min(1) @Max(100) Short workers,
        @Min(1) @Max(7) Short days,
        @NotNull(message = "Day is required") LocalDate day,
        @NotNull(message = "Time is required") LocalTime start,
        @NotNull(message = "PIN code is required") @Pattern(regexp = "[1-9]\\d{5}", message = "PIN code must have 6 digits") String pincode,
        @NotBlank(message = "Place is required") @Size(max = 300) String place,
        @Size(max = 500) String note,
        @Valid TripRequestDTO trip) {
}
