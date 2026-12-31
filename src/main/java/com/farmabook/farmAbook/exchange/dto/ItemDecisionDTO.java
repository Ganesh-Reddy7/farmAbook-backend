package com.farmabook.farmAbook.exchange.dto;

import com.farmabook.farmAbook.exchange.enums.ItemDecision;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The note is needed to remove an item. The owner reads it. */
public record ItemDecisionDTO(
        @NotNull(message = "Decision is required") ItemDecision decision, @Size(max = 300) String note) {
}
