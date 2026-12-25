package com.farmabook.farmAbook.market.dto;

import com.farmabook.farmAbook.common.util.Base64Image;
import com.farmabook.farmAbook.market.entity.MarketDispute;
import com.farmabook.farmAbook.market.enums.DisputeReason;
import com.farmabook.farmAbook.market.enums.DisputeStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record DisputeDTO(
        UUID orderId,
        String openedBy,
        DisputeReason reason,
        String description,
        String image,
        DisputeStatus status,
        String resolution,
        BigDecimal refundAmount,
        LocalDateTime createdAt) {

    public static DisputeDTO of(MarketDispute dispute) {
        return new DisputeDTO(dispute.getOrderId(), dispute.getOpenedBy().getDisplayName(), dispute.getReason(),
                dispute.getDescription(), dispute.getPhoto() == null ? null : Base64Image.encode(dispute.getPhoto()),
                dispute.getStatus(), dispute.getResolution(), dispute.getRefundAmount(), dispute.getCreatedAt());
    }
}
