package com.farmabook.farmAbook.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class RoleAssignmentRequestDTO {
    @NotBlank(message = "Role type is required")
    @Pattern(regexp = "FARMER|VENDOR|CUSTOMER|ADMIN", message = "Invalid role type")
    private String roleType;
}