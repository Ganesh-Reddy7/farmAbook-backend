package com.farmabook.farmAbook.shop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Where the goods go. Left out when the farmer comes to the shop. */
public record DeliveryDTO(
        @NotBlank @Pattern(regexp = "[1-9]\\d{5}", message = "PIN code must have 6 digits") String pincode,
        @NotBlank @Size(max = 300) String place) {
}
