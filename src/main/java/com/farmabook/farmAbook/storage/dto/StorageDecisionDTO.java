package com.farmabook.farmAbook.storage.dto;

import com.farmabook.farmAbook.storage.enums.StorageStatus;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record StorageDecisionDTO(
        @NotNull(message = "Status is required") StorageStatus status, @Size(max = 300) String note) {
}
