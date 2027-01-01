package com.farmabook.farmAbook.storage.service;

import com.farmabook.farmAbook.storage.repository.StorageBookingRepository;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Closes what nobody answered or used, and reminds of goods that should be fetched. */
@Slf4j
@Component
public class StorageJob {

    private final StorageBookingRepository bookingRepository;
    private final StorageBookingService bookingService;

    public StorageJob(StorageBookingRepository bookingRepository, StorageBookingService bookingService) {
        this.bookingRepository = bookingRepository;
        this.bookingService = bookingService;
    }

    /** One transaction per booking, so that one failure does not hold up the others. */
    @Scheduled(initialDelayString = "PT4M", fixedDelayString = "PT10M")
    public void run() {
        LocalDateTime now = StorageSpace.now();
        LocalDate today = now.toLocalDate();
        bookingRepository.findForgotten(now, today.minusDays(StorageBookingService.DAYS_TO_BRING))
                .forEach(id -> attempt(id, () -> bookingService.expire(id)));
        bookingRepository.findOfClosedAccounts().forEach(id -> attempt(id, () -> bookingService.cancelOfClosedAccount(id)));
        // Not at night, as phones show it
        if (now.getHour() >= 7) {
            bookingRepository.findToRemind(today, today.plusDays(StorageBookingService.DAYS_TO_REMIND))
                    .forEach(id -> attempt(id, () -> bookingService.remind(id)));
        }
    }

    private void attempt(UUID bookingId, Runnable step) {
        try {
            step.run();
        } catch (RuntimeException e) {
            log.error("Could not update storage booking {}", bookingId, e);
        }
    }
}
