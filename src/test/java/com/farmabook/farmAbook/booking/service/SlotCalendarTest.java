package com.farmabook.farmAbook.booking.service;

import com.farmabook.farmAbook.booking.dto.DaySlotsDTO;
import com.farmabook.farmAbook.booking.entity.ServiceBooking;
import com.farmabook.farmAbook.booking.entity.ServiceOffering;
import com.farmabook.farmAbook.booking.entity.ServiceProvider;
import com.farmabook.farmAbook.booking.entity.WeeklySlot;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class SlotCalendarTest {

    private static final LocalDate MONDAY = LocalDate.of(2027, 1, 4);
    private static final LocalTime SIX = LocalTime.of(6, 0);
    private static final LocalTime EIGHT = LocalTime.of(8, 0);
    private static final LocalTime TEN = LocalTime.of(10, 0);

    private final ServiceOffering offering = new ServiceOffering();
    private final List<ServiceBooking> bookings = new ArrayList<>();
    private OtherWork.Machines machines = OtherWork.Machines.NONE;
    private LocalDateTime now = MONDAY.minusDays(1).atTime(12, 0);

    @BeforeEach
    void setUp() {
        offering.setProvider(new ServiceProvider());
        offering.setMachines((short) 2);
        // Mondays twice, Wednesdays once
        offering.setSlots(Set.of(slot(1, EIGHT, TEN), slot(1, SIX, EIGHT), slot(3, SIX, EIGHT)));
    }

    @Test
    void hasOnlyTheDaysOnWhichTheProviderWorks() {
        List<DaySlotsDTO> days = calendar().days(MONDAY, 7);
        assertThat(days).extracting(DaySlotsDTO::day).containsExactly(MONDAY, MONDAY.plusDays(2));
        assertThat(days.get(0).slots()).containsExactly(new DaySlotsDTO.Slot(SIX, EIGHT, 2), new DaySlotsDTO.Slot(EIGHT, TEN, 2));
        offering.getProvider().setDaysOff(Set.of(MONDAY));
        assertThat(calendar().nextFree(MONDAY, 7)).contains(MONDAY.plusDays(2));
        assertThat(calendar().findFree(MONDAY, SIX, 1, 1)).isEmpty();
    }

    @Test
    void everyBookingTakesOneMachine() {
        book(SIX, EIGHT);
        assertThat(calendar().findFree(MONDAY, SIX, 1, 1)).get().extracting(DaySlotsDTO.Slot::free).isEqualTo(1);
        book(SIX, EIGHT);
        assertThat(calendar().findFree(MONDAY, SIX, 1, 1)).isEmpty();
        assertThat(calendar().findFree(MONDAY, EIGHT, 1, 1)).get().extracting(DaySlotsDTO.Slot::free).isEqualTo(2);
        assertThat(calendar().findFree(MONDAY.plusDays(7), SIX, 1, 1)).isPresent();
    }

    @Test
    void aBookingOfOldTimesTakesAllTimesItTouches() {
        offering.setMachines((short) 1);
        book(LocalTime.of(7, 0), LocalTime.of(9, 0));
        assertThat(calendar().findFree(MONDAY, SIX, 1, 1)).isEmpty();
        assertThat(calendar().findFree(MONDAY, EIGHT, 1, 1)).isEmpty();
    }

    @Test
    void theProviderNeedsTimeToGetThere() {
        now = MONDAY.atTime(5, 0);
        assertThat(calendar().days(MONDAY, 1).get(0).slots()).extracting(DaySlotsDTO.Slot::start).containsExactly(EIGHT);
        now = MONDAY.atTime(6, 0);
        assertThat(calendar().days(MONDAY, 1)).isEmpty();
    }

    @Test
    void cannotBeBookedTooFarAhead() {
        LocalDate last = now.toLocalDate().plusDays(SlotCalendar.DAYS_AHEAD);
        assertThat(calendar().days(last.minusDays(6), 30)).extracting(DaySlotsDTO::day)
                .isNotEmpty().allMatch(day -> !day.isAfter(last));
    }

    @Test
    void otherWorkTakesMachinesOnlyWhenNoneIsLeftOver() {
        List<OtherWork.Job> jobs = List.of(job(1, 7, 9), job(1, 7, 8), job(2, 9, 10));
        machines = new OtherWork.Machines(2, jobs);
        assertThat(calendar().days(MONDAY, 1).get(0).slots()).extracting(DaySlotsDTO.Slot::free).as("one, then both")
                .containsExactly(1, 0);
        book(SIX, EIGHT);
        assertThat(calendar().findFree(MONDAY, SIX, 1, 1)).isEmpty();
        machines = new OtherWork.Machines(3, jobs); // the third is not offered
        assertThat(calendar().days(MONDAY, 1).get(0).slots()).extracting(DaySlotsDTO.Slot::free).containsExactly(1, 1);
    }

    @Test
    void aGroupIsSharedByWorkersAndDays() {
        offering.setMachines((short) 10);
        offering.setSlots(Set.of(slot(1, SIX, EIGHT), slot(2, SIX, EIGHT), slot(3, SIX, EIGHT), slot(5, SIX, EIGHT)));
        ServiceBooking b = book(SIX, EIGHT);
        b.setWorkers((short) 6);
        b.setDays((short) 2);
        assertThat(calendar().days(MONDAY, 3)).extracting(day -> day.slots().get(0).free()).containsExactly(4, 4, 10);
        assertThat(calendar().findFree(MONDAY, SIX, 3, 4)).isPresent();
        assertThat(calendar().findFree(MONDAY, SIX, 1, 5)).isEmpty();
        assertThat(calendar().findFree(MONDAY.plusDays(1), SIX, 2, 5)).as("too few on the first day").isEmpty();
        assertThat(calendar().findFree(MONDAY.plusDays(2), SIX, 1, 10)).isPresent();
        assertThat(calendar().findFree(MONDAY.plusDays(2), SIX, 2, 1)).as("no work on Thursday").isEmpty();
    }

    private static OtherWork.Job job(int machine, int from, int to) {
        return new OtherWork.Job(machine, MONDAY.atTime(from, 0), MONDAY.atTime(to, 0));
    }

    private SlotCalendar calendar() {
        return new SlotCalendar(offering, bookings, machines, now);
    }

    private ServiceBooking book(LocalTime start, LocalTime end) {
        ServiceBooking b = new ServiceBooking();
        b.setDay(MONDAY);
        b.setStartTime(start);
        b.setEndTime(end);
        bookings.add(b);
        return b;
    }

    private static WeeklySlot slot(int weekday, LocalTime start, LocalTime end) {
        return new WeeklySlot((short) weekday, start, end);
    }
}
