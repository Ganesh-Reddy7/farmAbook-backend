package com.farmabook.farmAbook.booking.service;

import com.farmabook.farmAbook.booking.dto.DaySlotsDTO;
import com.farmabook.farmAbook.booking.entity.ServiceBooking;
import com.farmabook.farmAbook.booking.entity.ServiceOffering;
import com.farmabook.farmAbook.booking.entity.WeeklySlot;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Works out which times of an offering are free: its weekly times without days off, less what is booked or needed for other work. */
final class SlotCalendar {

    static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    /** So far ahead can be booked. */
    static final int DAYS_AHEAD = 60;

    /** The provider has to get there. */
    static final int HOURS_BEFORE = 2;

    private final ServiceOffering offering;
    private final List<ServiceBooking> bookings;
    private final OtherWork.Machines machines;
    private final LocalDateTime now;

    /** @param bookings the open ones of this offering */
    SlotCalendar(ServiceOffering offering, List<ServiceBooking> bookings, OtherWork.Machines machines, LocalDateTime now) {
        this.offering = offering;
        this.bookings = bookings;
        this.machines = machines;
        this.now = now;
    }

    static LocalDateTime now() {
        return LocalDateTime.now(INDIA);
    }

    static LocalDate today() {
        return LocalDate.now(INDIA);
    }

    /** Only days on which the provider works. */
    List<DaySlotsDTO> days(LocalDate from, int count) {
        List<DaySlotsDTO> days = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            LocalDate day = from.plusDays(i);
            List<DaySlotsDTO.Slot> slots = slotsOf(day);
            if (!slots.isEmpty()) days.add(new DaySlotsDTO(day, slots));
        }
        return days;
    }

    Optional<LocalDate> nextFree(LocalDate from, int count) {
        for (int i = 0; i < count; i++) {
            LocalDate day = from.plusDays(i);
            if (slotsOf(day).stream().anyMatch(slot -> slot.free() > 0)) return Optional.of(day);
        }
        return Optional.empty();
    }

    /** The time that begins then, when so many places are free on each of the days in a row. */
    Optional<DaySlotsDTO.Slot> findFree(LocalDate day, LocalTime start, int days, int places) {
        for (int i = 1; i < days; i++) {
            if (findFree(day.plusDays(i), start, 1, places).isEmpty()) return Optional.empty();
        }
        return slotsOf(day).stream().filter(slot -> slot.start().equals(start) && slot.free() >= places).findFirst();
    }

    private List<DaySlotsDTO.Slot> slotsOf(LocalDate day) {
        if (offering.getProvider().getDaysOff().contains(day) || day.isAfter(now.toLocalDate().plusDays(DAYS_AHEAD))) {
            return List.of();
        }
        return offering.getSlots().stream()
                .filter(slot -> slot.weekday() == day.getDayOfWeek().getValue())
                .filter(slot -> day.atTime(slot.startTime()).isAfter(now.plusHours(HOURS_BEFORE)))
                .sorted(Comparator.comparing(WeeklySlot::startTime))
                .map(slot -> new DaySlotsDTO.Slot(slot.startTime(), slot.endTime(),
                        Math.max(0, offering.getMachines() - taken(day, slot) - machines.missing(
                                offering.getMachines(), day.atTime(slot.startTime()), day.atTime(slot.endTime())))))
                .toList();
    }

    /** Also counts bookings from before the provider changed the times. */
    private int taken(LocalDate day, WeeklySlot slot) {
        return bookings.stream()
                .filter(b -> b.isOn(day) && slot.overlaps(b.getStartTime(), b.getEndTime()))
                .mapToInt(ServiceBooking::places).sum();
    }
}
