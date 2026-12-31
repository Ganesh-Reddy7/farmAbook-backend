package com.farmabook.farmAbook.exchange.dto;

import com.farmabook.farmAbook.exchange.enums.ReportReason;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReportRequestDTO(
        @NotNull(message = "Reason is required") ReportReason reason, @Size(max = 300) String note) {
}
