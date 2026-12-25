package com.farmabook.farmAbook.market.dto;

import com.farmabook.farmAbook.common.util.Base64Image;
import com.farmabook.farmAbook.market.enums.VerificationDocument;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record VerificationRequestDTO(
        @NotNull(message = "Document type is required") VerificationDocument documentType,
        @NotBlank(message = "Photo is required")
        @Size(max = Base64Image.MAX_LENGTH, message = "Photo is too large") String image) {
}
