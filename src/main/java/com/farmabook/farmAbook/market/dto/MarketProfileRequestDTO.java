package com.farmabook.farmAbook.market.dto;

import com.farmabook.farmAbook.market.enums.BuyerType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record MarketProfileRequestDTO(
        @NotBlank(message = "Name is required") @Size(max = 150) String displayName,
        BuyerType buyerType,
        @NotBlank(message = "Address is required") @Size(max = 500) String address,
        @NotNull(message = "District is required") UUID districtId,
        @Pattern(regexp = "^$|^[A-Za-z0-9._-]{2,64}@[A-Za-z0-9.-]{2,34}$", message = "UPI ID is not valid") String upiId) {
}
