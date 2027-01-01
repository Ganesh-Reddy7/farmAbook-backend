package com.farmabook.farmAbook.shop.dto;

import com.farmabook.farmAbook.shop.enums.ReportReason;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ShopReportDTO(@NotNull(message = "Reason is required") ReportReason reason, @Size(max = 300) String note) {
}
