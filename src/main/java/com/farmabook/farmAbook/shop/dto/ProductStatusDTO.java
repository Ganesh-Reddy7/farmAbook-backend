package com.farmabook.farmAbook.shop.dto;

import com.farmabook.farmAbook.shop.enums.ProductStatus;

import jakarta.validation.constraints.NotNull;

public record ProductStatusDTO(@NotNull(message = "Status is required") ProductStatus status) {
}
