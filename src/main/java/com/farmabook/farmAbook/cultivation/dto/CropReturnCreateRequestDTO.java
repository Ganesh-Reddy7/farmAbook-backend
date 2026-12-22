package com.farmabook.farmAbook.cultivation.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Data
public class CropReturnCreateRequestDTO {
    @NotNull(message = "Crop cycle is required")
    private UUID cycleId;

    @NotNull(message = "Date is required")
    private LocalDate date;

    @NotNull(message = "Amount is required")
    @PositiveOrZero(message = "Amount cannot be negative")
    @Digits(integer = 10, fraction = 2, message = "Amount is too large or has more than 2 decimals")
    private BigDecimal amount;

    @PositiveOrZero(message = "Quantity cannot be negative")
    @Digits(integer = 10, fraction = 2, message = "Quantity is too large or has more than 2 decimals")
    private BigDecimal quantity; // optional, treated as 0

    @Size(max = 255, message = "Description is too long")
    private String description;
}
