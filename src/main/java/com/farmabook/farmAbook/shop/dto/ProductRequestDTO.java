package com.farmabook.farmAbook.shop.dto;

import com.farmabook.farmAbook.shop.enums.LabelColour;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/** What is needed besides these depends on the category. */
public record ProductRequestDTO(
        @NotBlank(message = "Category is required") String categoryCode,
        @NotBlank @Size(min = 2, max = 120, message = "Name must have 2 to 120 letters") String name,
        @Size(max = 100) String brand,
        @Size(max = 200) String composition,
        @Size(max = 2000) String description,
        @Size(max = 300) String usedFor,
        @NotBlank(message = "Pack is required") @Size(max = 60) String pack,
        @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal mrp,
        @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal price,
        @NotNull(message = "Stock is required") @Min(0) @Max(1000000) Integer stock,
        boolean pickupOnly,
        LocalDate expiresOn,
        @Size(max = 60) String registrationNo,
        LabelColour labelColour) {
}
