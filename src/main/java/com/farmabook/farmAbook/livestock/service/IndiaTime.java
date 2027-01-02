package com.farmabook.farmAbook.livestock.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Days and hours as farmers know them, wherever the server is. */
final class IndiaTime {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    private IndiaTime() {
    }

    static LocalDate today() {
        return LocalDate.now(INDIA);
    }

    static LocalDateTime now() {
        return LocalDateTime.now(INDIA);
    }
}
