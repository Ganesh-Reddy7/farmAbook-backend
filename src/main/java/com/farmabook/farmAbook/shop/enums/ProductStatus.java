package com.farmabook.farmAbook.shop.enums;

public enum ProductStatus {
    ACTIVE, PAUSED,
    /** Deleted by the owner. Orders still have it. */
    CLOSED,
    /** Taken away by an admin. */
    REMOVED
}
