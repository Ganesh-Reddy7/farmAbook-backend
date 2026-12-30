package com.farmabook.farmAbook.booking.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** The times of one day. Those without a free machine are sent too, so the app can show them as taken. */
public record DaySlotsDTO(LocalDate day, List<Slot> slots) {

    public record Slot(LocalTime start, LocalTime end, int free) {
    }

    public boolean hasFree() {
        return slots.stream().anyMatch(slot -> slot.free() > 0);
    }
}
