package com.farmabook.farmAbook.exchange.enums;

import java.util.Set;

/** HANDED_OVER is only for renting: the item is with the other farmer. COMPLETED means returned, or sold. */
public enum DealStatus {
    REQUESTED,
    ACCEPTED,
    HANDED_OVER,
    COMPLETED,
    DECLINED,
    CANCELLED,
    EXPIRED;

    /** Something is still to be done. */
    public static final Set<DealStatus> OPEN = Set.of(REQUESTED, ACCEPTED, HANDED_OVER);

    /** The pieces are promised to somebody. A request alone takes none. */
    public static final Set<DealStatus> TAKING = Set.of(ACCEPTED, HANDED_OVER);

    /** Both sides may see each other's phone. */
    public boolean showsPhone() {
        return TAKING.contains(this) || this == COMPLETED;
    }
}
