package com.farmabook.farmAbook.booking.enums;

import java.util.Set;

public enum BookingStatus {
    REQUESTED, ACCEPTED, STARTED, COMPLETED, DECLINED, CANCELLED, EXPIRED;

    /** These keep their time taken. */
    public static final Set<BookingStatus> OPEN = Set.of(REQUESTED, ACCEPTED, STARTED);
}
