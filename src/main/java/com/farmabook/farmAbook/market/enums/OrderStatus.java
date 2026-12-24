package com.farmabook.farmAbook.market.enums;

/** The steps of an order, in the order they happen. */
public enum OrderStatus {
    AWAITING_FARMERS,   // farmers confirm that they still have the crop
    AWAITING_PAYMENT,
    PAYMENT_REVIEW,     // buyer sent the money, an admin checks that it arrived
    PAID,               // money is held, buyer arranges the pickup
    PICKUP_SCHEDULED,
    IN_TRANSIT,         // every farmer handed the crop over
    COMPLETED,
    DISPUTED,
    REFUNDED,
    CANCELLED
}
