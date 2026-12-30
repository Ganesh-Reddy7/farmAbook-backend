package com.farmabook.farmAbook.booking.entity;

import jakarta.persistence.Embeddable;

import java.time.LocalTime;

/** @param weekday 1 is Monday */
@Embeddable
public record WeeklySlot(Short weekday, LocalTime startTime, LocalTime endTime) {

    public boolean overlaps(LocalTime start, LocalTime end) {
        return startTime.isBefore(end) && endTime.isAfter(start);
    }
}
