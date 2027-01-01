package com.farmabook.farmAbook.shop.dto;

import com.farmabook.farmAbook.shop.enums.ReportReason;

import java.time.LocalDateTime;
import java.util.List;

public record ReportedProductDTO(ProductCardDTO product, String shopPhone, String statusNote, List<Report> reports) {

    public record Report(ReportReason reason, String note, LocalDateTime createdAt) {
    }
}
