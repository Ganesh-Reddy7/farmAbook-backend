package com.farmabook.farmAbook.market.dto;

import com.farmabook.farmAbook.market.enums.OrderItemStatus;
import com.farmabook.farmAbook.market.enums.QualityGrade;

import java.math.BigDecimal;
import java.util.UUID;

public record OrderItemDTO(
        UUID id,
        UUID listingId,
        PersonDTO seller,
        String sellerPhone,
        String variety,
        QualityGrade grade,
        String villageName,
        String districtName,
        BigDecimal quantity,
        BigDecimal price,
        BigDecimal amount,
        OrderItemStatus status,
        RatingDTO rating,
        TransportDTO transport) {
}
