package com.farmabook.farmAbook.market.dto;

import com.farmabook.farmAbook.market.entity.MarketOrder;
import com.farmabook.farmAbook.market.entity.MarketPayment;
import com.farmabook.farmAbook.market.enums.PaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record PaymentDTO(
        UUID id,
        UUID orderId,
        long orderNumber,
        String buyerName,
        BigDecimal amount,
        String reference,
        PaymentStatus status,
        String note,
        LocalDateTime submittedAt) {

    public static PaymentDTO of(MarketPayment payment) {
        MarketOrder order = payment.getOrder();
        return new PaymentDTO(payment.getId(), order.getId(), order.getOrderNumber(), order.getBuyer().getDisplayName(),
                payment.getAmount(), payment.getReference(), payment.getStatus(), payment.getNote(),
                payment.getSubmittedAt());
    }
}
