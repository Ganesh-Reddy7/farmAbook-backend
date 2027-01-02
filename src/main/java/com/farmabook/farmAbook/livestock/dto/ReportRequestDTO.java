package com.farmabook.farmAbook.livestock.dto;

import com.farmabook.farmAbook.livestock.enums.ReportReason;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReportRequestDTO(
        @NotNull(message = "Reason is required") ReportReason reason, @Size(max = 300) String note) {
}
