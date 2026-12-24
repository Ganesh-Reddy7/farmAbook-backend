package com.farmabook.farmAbook.identity.dto;

import com.farmabook.farmAbook.identity.enums.OnboardingStatus;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
@Data
public class SignupResponseDTO {
    private UUID id;
    private String username;
    private String phone;
    private String email;
    private Set<String> roles;
    private List<UserRoleResponseDTO> userRoles;
    private UUID farmerId;
    private Long legacyFarmerId; // set at login only; for legacy endpoints that still take a Long farmerId
    private Boolean isPhoneVerified;
    private Boolean isEmailVerified;
    private LocalDateTime createdAt;
}