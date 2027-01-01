package com.farmabook.farmAbook.shop.dto;

import com.farmabook.farmAbook.shop.enums.ShopEventType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** The place is that of the delivery, or of the shop when the farmer comes. */
public record OrderDetailDTO(
        OrderDTO order,
        List<Line> lines,
        BigDecimal deliveryCharge,
        String pincode,
        String place,
        String region,
        LocalTime opensAt,
        LocalTime closesAt,
        UUID enquiryId,
        String note,
        String reasonNote,
        boolean rated,
        List<Step> steps) {

    public record Line(UUID productId, String name, String pack, BigDecimal price, int quantity, BigDecimal total) {
    }

    public record Step(ShopEventType type, LocalDateTime at) {
    }
}
