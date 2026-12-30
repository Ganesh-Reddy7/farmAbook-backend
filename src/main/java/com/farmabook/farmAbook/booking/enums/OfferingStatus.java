package com.farmabook.farmAbook.booking.enums;

/** Farmers only see services that an admin approved. */
public enum OfferingStatus {
    PENDING, APPROVED, REJECTED,
    /** Taken away by an admin. Only an admin can bring it back. */
    STOPPED
}
