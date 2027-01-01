package com.farmabook.farmAbook.shop.enums;

/** Steps of an order or enquiry, and what is told about a shop. The app writes the sentences. */
public enum ShopEventType {
    PLACED, ACCEPTED, DECLINED, CANCELLED, READY, COMPLETED, PAID, EXPIRED, RATED,
    ENQUIRED, ANSWERED, ENQUIRY_CLOSED, ENQUIRY_EXPIRED,
    LICENCE_APPROVED, LICENCE_REJECTED, LICENCE_STOPPED,
    /** The licence ends within a month. */
    LICENCE_ENDS,
    PRODUCT_REMOVED, PRODUCT_RESTORED
}
