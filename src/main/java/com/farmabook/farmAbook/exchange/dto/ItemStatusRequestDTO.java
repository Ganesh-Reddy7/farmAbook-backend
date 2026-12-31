package com.farmabook.farmAbook.exchange.dto;

import com.farmabook.farmAbook.exchange.enums.ItemStatus;

import jakarta.validation.constraints.NotNull;

public record ItemStatusRequestDTO(@NotNull(message = "Status is required") ItemStatus status) {
}
