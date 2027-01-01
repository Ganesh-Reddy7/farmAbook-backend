package com.farmabook.farmAbook.storage.enums;

public enum StorageStatus {
    PENDING, APPROVED, REJECTED,
    /** Taken away by an admin. Only an admin can bring it back. */
    STOPPED
}
