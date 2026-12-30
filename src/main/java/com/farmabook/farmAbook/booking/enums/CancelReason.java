package com.farmabook.farmAbook.booking.enums;

import java.util.Set;

/** Why a booking was declined or cancelled. The app writes it in the user's language. */
public enum CancelReason {
    PLAN_CHANGED, FOUND_OTHER, PROVIDER_DID_NOT_COME,
    NO_TIME, TOO_FAR, MACHINE_BROKEN, FARMER_NOT_THERE,
    WEATHER, OTHER;

    private static final Set<CancelReason> OF_FARMERS =
            Set.of(PLAN_CHANGED, FOUND_OTHER, PROVIDER_DID_NOT_COME, WEATHER, OTHER);
    private static final Set<CancelReason> OF_PROVIDERS =
            Set.of(NO_TIME, TOO_FAR, MACHINE_BROKEN, FARMER_NOT_THERE, WEATHER, OTHER);

    public boolean fits(BookingSide side) {
        return (side == BookingSide.FARMER ? OF_FARMERS : OF_PROVIDERS).contains(this);
    }

    /** Says that somebody was missing, so it cannot be before the time of the booking. */
    public boolean isMissing() {
        return this == PROVIDER_DID_NOT_COME || this == FARMER_NOT_THERE;
    }
}
