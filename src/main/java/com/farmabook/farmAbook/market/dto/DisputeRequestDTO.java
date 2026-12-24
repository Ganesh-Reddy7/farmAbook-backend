package com.farmabook.farmAbook.market.dto;

import com.farmabook.farmAbook.common.util.Base64Image;
import com.farmabook.farmAbook.market.enums.DisputeReason;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DisputeRequestDTO(
        @NotNull(message = "Reason is required") DisputeReason reason,
        @NotBlank(message = "Description is required") @Size(max = 1000) String description,
        @Size(max = Base64Image.MAX_LENGTH, message = "Photo is too large") String image) {
}
