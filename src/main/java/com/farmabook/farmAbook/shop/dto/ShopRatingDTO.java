package com.farmabook.farmAbook.shop.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ShopRatingDTO(@NotNull @Min(1) @Max(5) Short stars, @Size(max = 500) String comment) {
}
