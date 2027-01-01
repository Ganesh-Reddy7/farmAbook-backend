package com.farmabook.farmAbook.shop.dto;

import com.farmabook.farmAbook.shop.enums.ProductDecision;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ProductDecisionDTO(
        @NotNull(message = "Decision is required") ProductDecision decision, @Size(max = 300) String note) {
}
