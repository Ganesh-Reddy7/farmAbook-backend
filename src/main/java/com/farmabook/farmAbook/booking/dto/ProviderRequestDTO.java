package com.farmabook.farmAbook.booking.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ProviderRequestDTO(
        @NotBlank(message = "Name is required") @Size(max = 150) String name,
        @NotNull(message = "Phone is required") @Pattern(regexp = "\\d{10}", message = "Phone must be 10 digits") String phone,
        @Size(max = 500) String about,
        @NotNull(message = "PIN code is required") @Pattern(regexp = "[1-9]\\d{5}", message = "PIN code must have 6 digits") String pincode,
        @NotNull(message = "Distance is required") @Min(1) @Max(300) Short radiusKm) {
}
