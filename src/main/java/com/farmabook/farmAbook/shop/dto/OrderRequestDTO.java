package com.farmabook.farmAbook.shop.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** The amount is what the farmer saw, so nobody pays a price that changed in the meantime. */
public record OrderRequestDTO(
        @NotEmpty(message = "Products are required") @Size(max = 50) List<@Valid @NotNull Line> lines,
        @Valid DeliveryDTO delivery,
        @NotNull @Digits(integer = 12, fraction = 2) BigDecimal amount,
        @Size(max = 500) String note) {

    public record Line(@NotNull UUID productId, @NotNull @Min(1) @Max(10000) Integer quantity) {
    }
}
