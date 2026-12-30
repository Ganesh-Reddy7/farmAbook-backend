package com.farmabook.farmAbook.booking.dto;

import com.farmabook.farmAbook.booking.enums.CancelReason;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record BookingReasonDTO(
        @NotNull(message = "Reason is required") CancelReason reason,
        @Size(max = 300) String note) {
}
