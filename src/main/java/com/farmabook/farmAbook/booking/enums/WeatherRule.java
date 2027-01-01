package com.farmabook.farmAbook.booking.enums;

/** What weather disturbs a work. The limits are in the weather module. */
public enum WeatherRule {
    /** Rain washes it off, wind carries it away and heat dries it. */
    SPRAYING,
    /** Drones without a spray. */
    FLYING,
    /** The crop has to be dry. */
    HARVEST,
    /** Machines in the field sink into wet soil. */
    SOIL,
    /** Wants a wet field, only heavy rain is bad. */
    PLANTING,
    /** Drilling and electric work, only heavy rain and storms are bad. */
    MACHINE,
    /** Goods on the road that must stay dry. */
    GOODS,
    /** People in the open. */
    OUTDOOR
}
