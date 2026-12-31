package com.farmabook.farmAbook.booking.dto;

import com.farmabook.farmAbook.booking.enums.PriceUnit;

import java.math.BigDecimal;

public record WorkPriceDTO(
        String workCode,
        String name,
        PriceUnit unit,
        BigDecimal price,
        BigDecimal minQuantity,
        BigDecimal maxQuantity,
        BigDecimal minCharge,
        BigDecimal maxLoad) {
}
