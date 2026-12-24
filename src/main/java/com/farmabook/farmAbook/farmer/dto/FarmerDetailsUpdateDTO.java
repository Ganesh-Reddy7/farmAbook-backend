package com.farmabook.farmAbook.farmer.dto;

import com.farmabook.farmAbook.farmer.enums.Gender;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import lombok.Data;
import lombok.ToString;

import java.time.LocalDate;
import java.util.UUID;

/** Fields left out (null) keep their saved value. */
@Data
public class FarmerDetailsUpdateDTO {

    @Past(message = "Date of birth must be in the past")
    private LocalDate dateOfBirth;

    private Gender gender;

    @ToString.Exclude
    @Pattern(regexp = "\\d{12}", message = "Aadhaar number must be 12 digits")
    private String aadhaarNumber;

    @Positive(message = "Farm size must be more than zero")
    private Double farmSizeInAcres;

    @Pattern(regexp = "\\d{6}", message = "Pincode must be 6 digits")
    private String pincode;

    // State, district and sub-district follow from the village
    private UUID villageId;
}
