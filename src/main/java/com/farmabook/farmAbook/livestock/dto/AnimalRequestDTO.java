package com.farmabook.farmAbook.livestock.dto;

import com.farmabook.farmAbook.livestock.enums.PriceFor;
import com.farmabook.farmAbook.livestock.enums.RaisedFor;
import com.farmabook.farmAbook.livestock.enums.Sex;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/** What does not fit the kind, such as the milk of an ox, is ignored. */
public record AnimalRequestDTO(
        @NotBlank(message = "Kind is required") String kindCode,
        String breedCode,
        @NotNull(message = "Please choose male or female") Sex sex,
        @NotNull @Min(0) @Max(360) Short ageMonths,
        @NotNull @Min(1) @Max(10000) Integer quantity,
        @NotNull @DecimalMin("1") @Digits(integer = 8, fraction = 2) BigDecimal price,
        @NotNull PriceFor priceFor,
        boolean negotiable,
        @DecimalMin("0.1") @Digits(integer = 2, fraction = 1) BigDecimal milkLitres,
        @Min(0) @Max(20) Short calvings,
        boolean pregnant,
        boolean withCalf,
        boolean trained,
        @DecimalMin("0.1") @Digits(integer = 4, fraction = 1) BigDecimal weightKg,
        RaisedFor raisedFor,
        Boolean vaccinated,
        @PastOrPresent LocalDate vaccinatedOn,
        @Size(max = 300) String healthNote,
        @Pattern(regexp = "\\d{12}", message = "An ear tag has 12 digits") String earTag,
        @Size(max = 1000) String description,
        @NotBlank @Pattern(regexp = "[1-9]\\d{5}", message = "PIN code must have 6 digits") String pincode,
        @NotBlank @Size(max = 300) String place,
        @AssertTrue(message = "Please confirm that the animal is yours") boolean confirmed) {
}
