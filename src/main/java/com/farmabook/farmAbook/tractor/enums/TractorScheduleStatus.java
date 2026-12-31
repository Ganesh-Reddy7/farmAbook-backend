package com.farmabook.farmAbook.tractor.enums;

public enum TractorScheduleStatus {
    PENDING,
    IN_PROGRESS,
    PAUSED,
    COMPLETED,
    CANCELLED;

    /** Its clock runs or has a break. */
    public boolean isOpen() {
        return this == IN_PROGRESS || this == PAUSED;
    }

    public boolean isUnfinished() {
        return this == PENDING || isOpen();
    }
}
