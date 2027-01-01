package com.farmabook.farmAbook.storage.enums;

/** Steps of a booking and what is told about a storage. The app writes the sentences. */
public enum StorageEventType {
    REQUESTED, ACCEPTED, DECLINED, CANCELLED, STORED, TAKEN_OUT, COMPLETED, PAID, EXPIRED,
    EXTENSION_ASKED, EXTENDED, EXTENSION_DECLINED,
    /** The time ends within some days. */
    DUE,
    LATE,
    RATED, STORAGE_APPROVED, STORAGE_REJECTED, STORAGE_STOPPED;

    /** Whether it is a step in the history of a booking, and not only a message. */
    public boolean isStep() {
        return this != DUE && this != LATE && this != RATED;
    }
}
