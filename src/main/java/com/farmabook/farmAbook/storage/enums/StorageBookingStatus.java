package com.farmabook.farmAbook.storage.enums;

import java.util.Set;

/** STORED: the goods are there. COMPLETED: all of them were taken out. */
public enum StorageBookingStatus {
    REQUESTED, ACCEPTED, STORED, COMPLETED, DECLINED, CANCELLED, EXPIRED;

    /** The space is promised or in use. A request alone takes none. */
    public static final Set<StorageBookingStatus> TAKING = Set.of(ACCEPTED, STORED);
}
