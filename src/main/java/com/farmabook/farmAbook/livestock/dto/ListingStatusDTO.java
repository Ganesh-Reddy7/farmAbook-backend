package com.farmabook.farmAbook.livestock.dto;

import com.farmabook.farmAbook.livestock.enums.ListingStatus;

import jakarta.validation.constraints.NotNull;

public record ListingStatusDTO(@NotNull(message = "Status is required") ListingStatus status) {
}
