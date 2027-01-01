package com.farmabook.farmAbook.booking.enums;

public enum ServiceEventType {
    REQUESTED, ACCEPTED, DECLINED, MOVED, CANCELLED, EXPIRED, STARTED, COMPLETED, PAID, RATED,
    SERVICE_APPROVED, SERVICE_REJECTED, SERVICE_STOPPED,
    /** Not a step: the weather turned bad for a booking. */
    WEATHER
}
