package com.farmabook.farmAbook.farmer.dto;

import com.farmabook.farmAbook.farmer.enums.Gender;
import com.farmabook.farmAbook.identity.enums.OnboardingStatus;

import lombok.Data;

import java.time.LocalDate;
import java.util.UUID;

@Data
public class FarmerResponseDTO {
    private UUID id;
    private UUID userId;
    private String name;
    private String phoneNumber;
    private Gender gender;
    private LocalDate dateOfBirth;

    // Location — return both UUID and name for frontend display
    private UUID stateId;
    private String stateName;
    private UUID districtId;
    private String districtName;
    private UUID subDistrictId;
    private String subDistrictName;
    private UUID villageId;
    private String villageName;
    private UUID farmerId;
    private double profileSetupPercentage;
    private boolean IsProfileComplete;
    private OnboardingStatus onboardingStatus;
}
