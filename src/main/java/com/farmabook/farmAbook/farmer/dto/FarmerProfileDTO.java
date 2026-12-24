package com.farmabook.farmAbook.farmer.dto;

import com.farmabook.farmAbook.farmer.enums.Gender;
import lombok.Data;

import java.time.LocalDate;
import java.util.UUID;

/** The logged-in farmer's own details. */
@Data
public class FarmerProfileDTO {
    private UUID farmerId;
    private String name;
    private LocalDate dateOfBirth;
    private Gender gender;
    private String maskedAadhaar; // only the last four digits are readable
    private Double farmSizeAcres;
    private String pincode;

    private UUID villageId;
    private String villageName;
    private String subDistrictName;
    private String districtName;
    private String stateName;

    private Integer profileSetupPercentage;
    private Boolean profileComplete;
}
