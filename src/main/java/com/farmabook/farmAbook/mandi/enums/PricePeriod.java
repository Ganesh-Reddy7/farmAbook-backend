package com.farmabook.farmAbook.mandi.enums;

/** Over how long prices are compared. Not every market reports every day, so an older report counts for a while. */
public enum PricePeriod {
    DAY(1, 21),
    WEEK(7, 21),
    MONTH(30, 45);

    private final int days;
    private final int oldestDays;

    PricePeriod(int days, int oldestDays) {
        this.days = days;
        this.oldestDays = oldestDays;
    }

    /** The price before is at least this many days older. */
    public int days() {
        return days;
    }

    /** Reports from before that many days are not compared with. */
    public int oldestDays() {
        return oldestDays;
    }
}
