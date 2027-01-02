package com.farmabook.farmAbook.livestock.enums;

import java.util.Set;

/** ACCEPTED means that both may call each other and meet. Several buyers can be accepted for one animal. */
public enum RequestStatus {
    REQUESTED,
    ACCEPTED,
    SOLD,
    DECLINED,
    CANCELLED,
    EXPIRED;

    public static final Set<RequestStatus> OPEN = Set.of(REQUESTED, ACCEPTED);

    /** Both sides may see each other's phone. */
    public boolean showsPhone() {
        return this == ACCEPTED || this == SOLD;
    }
}
