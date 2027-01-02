package com.farmabook.farmAbook.livestock.enums;

import java.util.Set;

/** EXPIRED can be renewed. CLOSED by the owner or sold, REMOVED by an admin. */
public enum ListingStatus {
    ACTIVE,
    PAUSED,
    EXPIRED,
    CLOSED,
    REMOVED;

    /** The owner can still change it. */
    public static final Set<ListingStatus> OPEN = Set.of(ACTIVE, PAUSED, EXPIRED);
}
