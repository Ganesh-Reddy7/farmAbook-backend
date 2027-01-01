package com.farmabook.farmAbook.shop.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record EnquiryRequestDTO(
        @NotNull @Min(1) @Max(1000) Integer quantity, boolean needsLoan, boolean givesOld, @Size(max = 500) String message) {
}
