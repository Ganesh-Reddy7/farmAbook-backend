package com.farmabook.farmAbook.market.dto;

import com.farmabook.farmAbook.market.enums.TradeSide;

import java.util.List;

/** What the user may see of an order. A seller gets the own items only. */
public record OrderDetailDTO(
        OrderSummaryDTO order,
        TradeSide side,
        String stateName,
        String deliveryAddress,
        String buyerPhone,
        List<OrderItemDTO> items,
        PaymentInstructionsDTO payTo,
        PaymentDTO payment,
        ShipmentDTO shipment,
        DisputeDTO dispute,
        List<PayoutDTO> payouts) {
}
