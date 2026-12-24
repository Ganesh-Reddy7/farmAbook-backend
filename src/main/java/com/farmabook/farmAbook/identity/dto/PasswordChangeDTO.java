package com.farmabook.farmAbook.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.ToString;

@Data
public class PasswordChangeDTO {

    @ToString.Exclude
    @NotBlank(message = "Current password is required")
    private String currentPassword;

    // BCrypt only reads the first 72 characters
    @ToString.Exclude
    @NotBlank(message = "New password is required")
    @Size(min = 8, max = 72, message = "Password must be 8 to 72 characters")
    private String newPassword;
}
