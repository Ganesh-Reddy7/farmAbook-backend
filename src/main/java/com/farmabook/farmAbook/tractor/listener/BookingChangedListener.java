package com.farmabook.farmAbook.tractor.listener;

import com.farmabook.farmAbook.booking.event.BookingChangedEvent;
import com.farmabook.farmAbook.tractor.service.BookingJobs;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Keeps the tractor jobs the same as the bookings they come from. */
@Component
public class BookingChangedListener {

    private final BookingJobs bookingJobs;

    public BookingChangedListener(BookingJobs bookingJobs) {
        this.bookingJobs = bookingJobs;
    }

    // Synchronous on purpose: the booking and its job change together or not at all
    @EventListener
    public void onBookingChanged(BookingChangedEvent event) {
        bookingJobs.follow(event.booking(), event.type());
    }
}
