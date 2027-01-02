package com.farmabook.farmAbook.livestock.dto;

import com.farmabook.farmAbook.common.util.Base64Image;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** JPEG or PNG as Base64 text. */
public record PhotoDataDTO(@NotBlank @Size(max = Base64Image.MAX_LENGTH, message = "The picture is too large") String image) {
}
