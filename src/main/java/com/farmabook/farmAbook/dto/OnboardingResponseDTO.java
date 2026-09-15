package com.farmabook.farmAbook.dto;

import com.farmabook.farmAbook.enums.OnboardingStatus;
import com.farmabook.farmAbook.enums.Role;
import lombok.Data;

import java.util.UUID;
@Data
public class OnboardingResponseDTO {
    private UUID userId;
    private String username;
    private String phone;
    private Role role;
    private OnboardingStatus onboardingStatus;  // will always be ONBOARDED after this step
    private UUID stateId;
    private UUID districtId;
    private UUID subDistrictId;
    private UUID villageId;
}
