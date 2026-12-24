package com.farmabook.farmAbook.market.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record DisputeDecisionDTO(
        @NotNull(message = "Refund is required") @DecimalMin("0") @Digits(integer = 12, fraction = 2) BigDecimal refundAmount,
        @NotBlank(message = "Reason is required") @Size(max = 500) String resolution) {
}
