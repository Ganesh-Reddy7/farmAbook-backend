package com.farmabook.farmAbook.booking.dto;

import com.farmabook.farmAbook.booking.enums.OfferingStatus;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Everything but an approval needs a reason. */
public record OfferingDecisionDTO(@NotNull(message = "Decision is required") OfferingStatus status, @Size(max = 300) String note) {
}
