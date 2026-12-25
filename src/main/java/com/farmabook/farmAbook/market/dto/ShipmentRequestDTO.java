package com.farmabook.farmAbook.market.dto;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record ShipmentRequestDTO(
        @NotNull(message = "Pickup date is required")
        @FutureOrPresent(message = "Pickup date cannot be in the past") LocalDate pickupDate,
        @NotBlank(message = "Vehicle number is required") @Size(max = 20) String vehicleNumber,
        @NotBlank(message = "Driver's name is required") @Size(max = 100) String driverName,
        @Pattern(regexp = "^[6-9]\\d{9}$", message = "Driver's phone number is not valid")
        @NotNull(message = "Driver's phone number is required") String driverPhone) {
}
