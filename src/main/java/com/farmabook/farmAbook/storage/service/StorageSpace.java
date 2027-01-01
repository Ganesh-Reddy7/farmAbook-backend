package com.farmabook.farmAbook.storage.service;

import com.farmabook.farmAbook.storage.entity.StorageBooking;
import com.farmabook.farmAbook.storage.enums.StorageBookingStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/** How much space of a storage is free. Only what the owner agreed to takes space, requests do not. */
class StorageSpace {

    static final int DAYS_AHEAD = 180;
    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    private final BigDecimal capacity;
    private final List<StorageBooking> bookings;
    private final LocalDate today;

    /** @param bookings of this storage, others than those in StorageBookingStatus.TAKING are left out */
    StorageSpace(BigDecimal capacity, List<StorageBooking> bookings, LocalDate today) {
        this.capacity = capacity;
        this.bookings = bookings.stream().filter(b -> StorageBookingStatus.TAKING.contains(b.getStatus())).toList();
        this.today = today;
    }

    static LocalDate today() {
        return LocalDate.now(INDIA);
    }

    static LocalDateTime now() {
        return LocalDateTime.now(INDIA);
    }

    /** The space that is free on every one of these days. It only gets less on days when something begins. */
    BigDecimal freeBetween(LocalDate from, LocalDate to) {
        BigDecimal most = bookings.stream().map(StorageBooking::getFromDay)
                .filter(day -> day.isAfter(from) && !day.isAfter(to))
                .map(this::usedOn).reduce(usedOn(from), BigDecimal::max);
        return capacity.subtract(most);
    }

    private BigDecimal usedOn(LocalDate day) {
        return bookings.stream().filter(b -> !day.isBefore(b.getFromDay()) && !day.isAfter(endOf(b)))
                .map(StorageBooking::getRemaining).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** What is late still takes its space today. */
    private LocalDate endOf(StorageBooking b) {
        return b.getStatus() == StorageBookingStatus.STORED && b.getToDay().isBefore(today) ? today : b.getToDay();
    }
}
