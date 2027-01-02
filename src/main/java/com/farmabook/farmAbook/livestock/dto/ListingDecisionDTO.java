package com.farmabook.farmAbook.livestock.dto;

import com.farmabook.farmAbook.livestock.enums.ListingDecision;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The note is needed to remove a listing. The owner reads it. */
public record ListingDecisionDTO(
        @NotNull(message = "Decision is required") ListingDecision decision, @Size(max = 300) String note) {
}
