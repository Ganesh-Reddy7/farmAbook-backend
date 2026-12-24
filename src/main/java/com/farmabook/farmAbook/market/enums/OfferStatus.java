package com.farmabook.farmAbook.market.enums;

public enum OfferStatus {
    PENDING,    // waits for the farmer
    COUNTERED,  // waits for the buyer
    ACCEPTED,
    REJECTED,
    WITHDRAWN,
    EXPIRED;

    public boolean isOpen() {
        return this == PENDING || this == COUNTERED;
    }
}
