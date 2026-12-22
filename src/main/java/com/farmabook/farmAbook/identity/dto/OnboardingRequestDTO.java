package com.farmabook.farmAbook.identity.dto;

import com.farmabook.farmAbook.identity.enums.Role;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

@Data
public class OnboardingRequestDTO {
    @NotNull(message = "Role is required")
    private Role role;

    @NotNull(message = "State is required")
    private UUID stateId;

    @NotNull(message = "District is required")
    private UUID districtId;

    @NotNull(message = "Sub-district is required")
    private UUID subDistrictId;

    @NotNull(message = "Village is required")
    private UUID villageId;
}
