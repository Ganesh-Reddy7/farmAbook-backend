package com.farmabook.farmAbook.booking.service;

import com.farmabook.farmAbook.booking.repository.ServiceBookingRepository;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.stream.Stream;

/** Closes requests nobody answered, so that their time is free again, work nobody finished, and what closed accounts left. */
@Slf4j
@Component
public class BookingExpiryJob {

    private final ServiceBookingRepository bookingRepository;
    private final BookingService bookingService;

    public BookingExpiryJob(ServiceBookingRepository bookingRepository, BookingService bookingService) {
        this.bookingRepository = bookingRepository;
        this.bookingService = bookingService;
    }

    /** One transaction per booking, so that one failure does not hold up the others. */
    @Scheduled(initialDelayString = "PT2M", fixedDelayString = "PT10M")
    public void expire() {
        Stream.concat(bookingRepository.findUnanswered(SlotCalendar.now()).stream(),
                bookingRepository.findForgotten(SlotCalendar.today().minusDays(BookingService.DAYS_TO_FINISH)).stream())
                .forEach(id -> attempt(id, () -> bookingService.expire(id)));
        bookingRepository.findOfClosedAccounts().forEach(b ->
                attempt(b.getId(), () -> bookingService.cancelOfClosedAccount(b.getId(), b.getOfFarmer())));
    }

    private void attempt(UUID bookingId, Runnable step) {
        try {
            step.run();
        } catch (RuntimeException e) {
            log.error("Could not close service booking {}", bookingId, e);
        }
    }
}
