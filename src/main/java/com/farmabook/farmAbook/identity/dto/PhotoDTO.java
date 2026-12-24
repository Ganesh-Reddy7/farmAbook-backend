package com.farmabook.farmAbook.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

/** A JPEG or PNG picture as Base64. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PhotoDTO {

    // 500 KB of picture is about 700,000 characters of Base64
    @ToString.Exclude
    @NotBlank(message = "Photo is required")
    @Size(max = 700_000, message = "Photo is too large")
    private String image;
}
