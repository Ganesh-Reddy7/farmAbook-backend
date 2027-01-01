package com.farmabook.farmAbook.shop.dto;

import com.farmabook.farmAbook.shop.enums.LicenceStatus;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LicenceDecisionDTO(
        @NotNull(message = "Status is required") LicenceStatus status, @Size(max = 300) String note) {
}
