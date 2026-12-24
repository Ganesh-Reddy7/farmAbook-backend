package com.farmabook.farmAbook.market.dto;

import com.farmabook.farmAbook.common.util.Base64Image;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record InspectionResultDTO(
        boolean passed,
        @NotBlank(message = "Report is required") @Size(max = 500) String note,
        @Size(max = Base64Image.MAX_LENGTH, message = "Photo is too large") String image) {
}
