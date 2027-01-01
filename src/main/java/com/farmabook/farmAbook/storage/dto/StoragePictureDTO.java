package com.farmabook.farmAbook.storage.dto;

import com.farmabook.farmAbook.common.util.Base64Image;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A JPEG or PNG picture as Base64. */
public record StoragePictureDTO(
        @NotBlank(message = "Photo is required")
        @Size(max = Base64Image.MAX_LENGTH, message = "Photo is too large") String image) {
}
