package com.farmabook.farmAbook.livestock.enums;

/** Steps of a request and what is told about a listing. The app writes the sentences. */
public enum LivestockEventType {
    /** A buyer asks for an animal. */
    REQUESTED,
    /** A seller offers one to somebody who wants such an animal. */
    OFFERED,
    ACCEPTED,
    DECLINED,
    /** Another buyer got it, or it is no longer for sale. */
    TAKEN,
    CANCELLED,
    SOLD,
    /** Only told, it is no step. */
    RATED,
    EXPIRED,
    /** A new animal fits what the user wants. */
    MATCH,
    /** A listing ends in a few days. */
    ENDING,
    ENDED,
    REMOVED,
    RESTORED
}
