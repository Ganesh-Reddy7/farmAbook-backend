package com.farmabook.farmAbook.market.service;

import com.farmabook.farmAbook.market.dto.PaymentInstructionsDTO;
import com.farmabook.farmAbook.market.entity.MarketOrder;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** The account buyers pay to. Without one, orders can be placed but not paid. */
@Component
public class MarketPaymentSettings {

    private final String upiId;
    private final String payeeName;

    public MarketPaymentSettings(@Value("${market.payment.upi-id:}") String upiId,
                                 @Value("${market.payment.payee-name:FarmAbook}") String payeeName) {
        this.upiId = upiId.isBlank() ? null : upiId.trim();
        this.payeeName = payeeName;
    }

    public boolean isSetUp() {
        return upiId != null;
    }

    public PaymentInstructionsDTO instructionsFor(MarketOrder order) {
        return new PaymentInstructionsDTO(upiId, payeeName, order.getTotal());
    }
}
