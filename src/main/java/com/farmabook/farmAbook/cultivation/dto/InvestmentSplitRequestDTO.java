package com.farmabook.farmAbook.cultivation.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * One cost for several crops. It can be the cost of one of these, all finished: {@code bookingId} of a service,
 * {@code dealId} of a rent in Rent & Buy, {@code storageBookingId} of a storage, {@code shopOrderId} of a shop
 * or {@code livestockRequestId} of a bought animal.
 */
public record InvestmentSplitRequestDTO(
        @Size(max = 255) String description,
        @NotNull(message = "Date is required") LocalDate date,
        boolean paid,
        UUID bookingId,
        UUID dealId,
        UUID storageBookingId,
        UUID shopOrderId,
        UUID livestockRequestId,
        @NotNull @Size(min = 2, max = 20, message = "Choose 2 to 20 crops") List<@Valid @NotNull Share> shares) {

    public record Share(
            @NotNull(message = "Crop cycle is required") UUID cycleId,
            @NotNull @DecimalMin("0.01") @Digits(integer = 9, fraction = 2) BigDecimal amount) {
    }
}
