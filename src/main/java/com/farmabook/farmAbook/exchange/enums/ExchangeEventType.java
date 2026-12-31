package com.farmabook.farmAbook.exchange.enums;

/** Steps of a deal and what is told about an item. The app writes the sentences. */
public enum ExchangeEventType {
    REQUESTED,
    ACCEPTED,
    DECLINED,
    /** Declined because another farmer got it. */
    TAKEN,
    CANCELLED,
    HANDED_OVER,
    RETURNED,
    SOLD,
    PAID,
    EXPIRED,
    /** It should come back today. */
    DUE,
    LATE,
    RATED,
    ITEM_REMOVED,
    ITEM_RESTORED;

    /** Whether it is a step in the history of a deal, and not only a message. */
    public boolean isStep() {
        return this != DUE && this != LATE && this != RATED;
    }
}
