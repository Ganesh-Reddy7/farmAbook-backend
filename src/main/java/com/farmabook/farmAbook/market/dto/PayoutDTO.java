package com.farmabook.farmAbook.market.dto;

import com.farmabook.farmAbook.market.entity.MarketOrder;
import com.farmabook.farmAbook.market.entity.MarketPayout;
import com.farmabook.farmAbook.market.entity.MarketProfile;
import com.farmabook.farmAbook.market.enums.PayoutKind;
import com.farmabook.farmAbook.market.enums.PayoutStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record PayoutDTO(
        UUID id,
        UUID orderId,
        long orderNumber,
        String payeeName,
        String upiId,
        PayoutKind kind,
        BigDecimal amount,
        PayoutStatus status,
        String reference,
        LocalDateTime createdAt) {

    public static PayoutDTO of(MarketPayout payout) {
        MarketOrder order = payout.getOrder();
        MarketProfile payee = payout.getPayee();
        return new PayoutDTO(payout.getId(), order.getId(), order.getOrderNumber(), payee.getDisplayName(),
                payee.getUpiId(), payout.getKind(), payout.getAmount(), payout.getStatus(), payout.getReference(),
                payout.getCreatedAt());
    }
}
