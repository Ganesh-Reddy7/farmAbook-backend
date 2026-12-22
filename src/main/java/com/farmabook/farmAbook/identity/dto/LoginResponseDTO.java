package com.farmabook.farmAbook.identity.dto;

import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.identity.enums.OnboardingStatus;
import com.farmabook.farmAbook.identity.enums.Role;

import lombok.Data;

import java.util.UUID;
@Data
public class LoginResponseDTO {
    private String token;
    private SignupResponseDTO user;                      // null if not yet onboarded
}
