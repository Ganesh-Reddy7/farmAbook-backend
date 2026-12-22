package com.farmabook.farmAbook.farmer.dto;

import com.farmabook.farmAbook.catalog.location.entity.District;
import com.farmabook.farmAbook.catalog.location.entity.State;
import com.farmabook.farmAbook.catalog.location.entity.SubDistrict;
import com.farmabook.farmAbook.catalog.location.entity.Village;
import com.farmabook.farmAbook.farmer.enums.Gender;
import com.farmabook.farmAbook.identity.enums.OnboardingStatus;
import com.farmabook.farmAbook.identity.enums.Role;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.time.LocalDate;
import java.util.UUID;

@Data
public class FarmerProfileUpdateDTO {

    private String name;

    private LocalDate dateOfBirth;

    private Gender gender;

    @Pattern(regexp = "\\d{12}", message = "Aadhaar number must be 12 digits")
    private String aadhaarNumber;

    private Double farmSizeInAcres;

    private String pincode;

    // Only the deepest level is accepted from the client —
    // state/district/subDistrict are derived server-side in FarmerService
    private UUID villageId;
}

