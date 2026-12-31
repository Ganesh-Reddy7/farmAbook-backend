package com.farmabook.farmAbook.booking.service;

import com.farmabook.farmAbook.booking.entity.ServiceBooking;
import com.farmabook.farmAbook.booking.entity.ServiceOffering;
import com.farmabook.farmAbook.booking.enums.BookingStatus;
import com.farmabook.farmAbook.booking.repository.ServiceBookingRepository;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Makes the calendars of offerings with everything that takes their time from today on. */
@Component
class ProviderCalendars {

    private final ServiceBookingRepository bookingRepository;
    private final List<OtherWork> otherWork;

    ProviderCalendars(ServiceBookingRepository bookingRepository, List<OtherWork> otherWork) {
        this.bookingRepository = bookingRepository;
        this.otherWork = otherWork;
    }

    /** By the id of the offering. */
    Map<UUID, SlotCalendar> of(Collection<ServiceOffering> offerings) {
        Map<UUID, List<ServiceBooking>> bookings = bookings(offerings).stream()
                .collect(Collectors.groupingBy(b -> b.getOffering().getId()));
        Map<UUID, OtherWork.Machines> machines = machines(offerings);
        LocalDateTime now = SlotCalendar.now();
        return offerings.stream().collect(Collectors.toMap(ServiceOffering::getId, o -> new SlotCalendar(o,
                bookings.getOrDefault(o.getId(), List.of()),
                machines.getOrDefault(o.getId(), OtherWork.Machines.NONE), now)));
    }

    /** The open ones. */
    List<ServiceBooking> bookings(Collection<ServiceOffering> offerings) {
        if (offerings.isEmpty()) return List.of();
        LocalDate today = SlotCalendar.today();
        return bookingRepository.findByOffering_IdInAndStatusInAndDayBetween(
                offerings.stream().map(ServiceOffering::getId).toList(), BookingStatus.OPEN, today,
                today.plusDays(SlotCalendar.DAYS_AHEAD));
    }

    Map<UUID, OtherWork.Machines> machines(Collection<ServiceOffering> offerings) {
        LocalDateTime from = SlotCalendar.today().atStartOfDay();
        Map<UUID, OtherWork.Machines> result = new HashMap<>();
        for (OtherWork work : otherWork) {
            Map<UUID, UUID> offeringByProvider = offerings.stream()
                    .filter(o -> o.getType().getCode().equals(work.serviceType()))
                    .collect(Collectors.toMap(o -> o.getProvider().getUserId(), ServiceOffering::getId));
            if (offeringByProvider.isEmpty()) continue;
            work.find(offeringByProvider.keySet(), from, from.plusDays(SlotCalendar.DAYS_AHEAD + 1))
                    .forEach((provider, machines) -> result.put(offeringByProvider.get(provider), machines));
        }
        return result;
    }
}
