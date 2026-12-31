package com.farmabook.farmAbook.booking.enums;

/** What a price is for. */
public enum PriceUnit {
    ACRE, FOOT, HOUR, JOB,

    /** One worker for one day. The limits of such a price are numbers of workers. */
    WORKER_DAY,

    /** Goods from one place to another, with a lowest charge and a largest load. */
    KM
}
