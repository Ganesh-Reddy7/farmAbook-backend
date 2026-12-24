package com.farmabook.farmAbook.market.dto;

import com.farmabook.farmAbook.market.enums.ListingStatus;

import jakarta.validation.constraints.NotNull;

public record ListingStatusRequestDTO(@NotNull(message = "Status is required") ListingStatus status) {
}
