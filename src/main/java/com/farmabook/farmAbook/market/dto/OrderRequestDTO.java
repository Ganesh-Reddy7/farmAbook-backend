package com.farmabook.farmAbook.market.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record OrderRequestDTO(
        @NotEmpty(message = "Order is empty") @Size(max = 50) List<@Valid OrderLineDTO> lines,
        @NotBlank(message = "Address is required") @Size(max = 500) String deliveryAddress) {
}
