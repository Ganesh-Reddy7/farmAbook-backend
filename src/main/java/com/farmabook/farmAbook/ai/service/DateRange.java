package com.farmabook.farmAbook.ai.service;

import java.time.LocalDate;

/** Both days are part of it. */
public record DateRange(LocalDate from, LocalDate to) {

    public boolean has(LocalDate day) {
        return day != null && !day.isBefore(from) && !day.isAfter(to);
    }
}
