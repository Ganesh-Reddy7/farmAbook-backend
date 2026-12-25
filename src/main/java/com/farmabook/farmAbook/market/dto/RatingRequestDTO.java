package com.farmabook.farmAbook.market.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RatingRequestDTO(
        @NotNull(message = "Rating is required") @Min(1) @Max(5) Short stars,
        @Size(max = 500) String comment) {
}
