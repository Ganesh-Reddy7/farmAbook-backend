package com.farmabook.farmAbook.dto;

import com.farmabook.farmAbook.entity.User;
import com.farmabook.farmAbook.enums.OnboardingStatus;
import com.farmabook.farmAbook.enums.Role;
import lombok.Data;

import java.util.UUID;
@Data
public class LoginResponseDTO {
    private String token;
    private SignupResponseDTO user;                      // null if not yet onboarded
}
