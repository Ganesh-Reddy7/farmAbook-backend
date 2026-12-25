package com.farmabook.farmAbook.market.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record PaymentRequestDTO(
        @NotBlank(message = "Transaction number is required")
        @Pattern(regexp = "^[A-Za-z0-9]{6,50}$", message = "Transaction number is not valid") String reference) {
}
