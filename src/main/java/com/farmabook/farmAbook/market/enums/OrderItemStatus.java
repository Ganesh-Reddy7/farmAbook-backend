package com.farmabook.farmAbook.market.enums;

public enum OrderItemStatus {
    PENDING, ACCEPTED, DECLINED, HANDED_OVER, DELIVERED, CANCELLED;

    /** Counts towards the total and the delivery. */
    public boolean isLive() {
        return this != DECLINED && this != CANCELLED;
    }
}
