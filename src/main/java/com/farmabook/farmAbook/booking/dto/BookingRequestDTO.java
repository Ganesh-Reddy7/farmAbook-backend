package com.farmabook.farmAbook.booking.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record BookingRequestDTO(
        @NotNull(message = "Provider is required") UUID offeringId,
        @NotBlank(message = "Work is required") String workCode,
        @NotNull(message = "Quantity is required") @DecimalMin("0.01") @Digits(integer = 6, fraction = 2) BigDecimal quantity,
        @NotNull(message = "Day is required") LocalDate day,
        @NotNull(message = "Time is required") LocalTime start,
        @NotNull(message = "PIN code is required") @Pattern(regexp = "[1-9]\\d{5}", message = "PIN code must have 6 digits") String pincode,
        @NotBlank(message = "Place is required") @Size(max = 300) String place,
        @Size(max = 500) String note) {
}
