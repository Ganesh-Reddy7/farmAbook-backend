package com.farmabook.farmAbook.weather.service;

import com.farmabook.farmAbook.booking.entity.ServiceBooking;
import com.farmabook.farmAbook.booking.enums.BookingStatus;
import com.farmabook.farmAbook.booking.repository.ServiceBookingRepository;
import com.farmabook.farmAbook.booking.service.ServiceNotices;
import com.farmabook.farmAbook.weather.entity.BookingWeather;
import com.farmabook.farmAbook.weather.enums.WorkRisk;
import com.farmabook.farmAbook.weather.repository.BookingWeatherRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** Tells both sides of a booking when the weather got worse than they know. Never changes the booking. */
@Service
public class BookingWeatherService {

    /** Who booked or moved so short ago has seen this weather while choosing the time. */
    private static final int HOURS_SEEN = 2;

    private final ServiceBookingRepository bookings;
    private final BookingWeatherRepository known;
    private final ServiceNotices notices;

    public BookingWeatherService(ServiceBookingRepository bookings, BookingWeatherRepository known, ServiceNotices notices) {
        this.bookings = bookings;
        this.known = known;
        this.notices = notices;
    }

    /**
     * @param checked the booking as it was when the forecast was asked; does nothing when its time has changed since
     * @param risk    the worst weather at its time, or null when it is good
     */
    @Transactional
    public void update(ServiceBooking checked, WorkRisk risk) {
        ServiceBooking booking = bookings.lock(checked.getId()).orElse(null);
        if (booking == null || !new BookingWeather(checked, null).isFor(booking)) return;
        BookingWeather before = known.findById(booking.getId()).filter(k -> k.isFor(booking)).orElse(null);
        if (before == null && booking.getUpdatedAt().isAfter(LocalDateTime.now().minusHours(HOURS_SEEN))) {
            known.save(new BookingWeather(booking, risk));
            return;
        }
        // Before the provider agreed there is nothing to rely on yet
        if (booking.getStatus() != BookingStatus.ACCEPTED || risk == null) return;
        if (before != null && before.getWorst() != null && risk.compareTo(before.getWorst()) >= 0) return;
        known.save(new BookingWeather(booking, risk));
        notices.aboutWeather(booking, risk.name());
    }
}
