package com.farmabook.farmAbook.shop.dto;

import com.farmabook.farmAbook.common.util.Base64Image;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record LicenceRequestDTO(
        @NotBlank(message = "Licence number is required") @Size(max = 60) String number,
        LocalDate validUntil,
        @NotBlank(message = "Photo is required")
        @Size(max = Base64Image.MAX_LENGTH, message = "The picture is too large") String document) {
}
