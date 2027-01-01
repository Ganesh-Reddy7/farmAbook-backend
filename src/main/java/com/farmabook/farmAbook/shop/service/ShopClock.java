package com.farmabook.farmAbook.shop.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Days and times in India. */
final class ShopClock {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    private ShopClock() {
    }

    static LocalDate today() {
        return LocalDate.now(INDIA);
    }

    static LocalDateTime now() {
        return LocalDateTime.now(INDIA);
    }
}
