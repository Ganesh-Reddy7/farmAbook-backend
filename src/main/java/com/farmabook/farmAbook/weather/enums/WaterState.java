package com.farmabook.farmAbook.weather.enums;

/** Whether the rain covers what crops use. */
public enum WaterState {
    /** Good rain is likely within three days, so watering can wait. */
    RAIN_COMING,
    /** The rain of the last week was enough. */
    ENOUGH,
    DRY
}
