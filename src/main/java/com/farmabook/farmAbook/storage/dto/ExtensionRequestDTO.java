package com.farmabook.farmAbook.storage.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ExtensionRequestDTO(@NotNull @Min(1) @Max(24) Short months) {
}
