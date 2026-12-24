package com.farmabook.farmAbook.identity.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.ToString;

@Data
public class AccountCloseDTO {

    @ToString.Exclude
    @NotBlank(message = "Password is required")
    private String password;
}
