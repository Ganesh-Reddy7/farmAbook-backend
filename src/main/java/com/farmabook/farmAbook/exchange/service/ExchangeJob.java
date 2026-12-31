package com.farmabook.farmAbook.exchange.service;

import com.farmabook.farmAbook.exchange.repository.ExchangeDealRepository;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.UUID;

/** Closes what nobody answered or finished, and reminds of what should come back. */
@Slf4j
@Component
public class ExchangeJob {

    private final ExchangeDealRepository dealRepository;
    private final DealService dealService;

    public ExchangeJob(ExchangeDealRepository dealRepository, DealService dealService) {
        this.dealRepository = dealRepository;
        this.dealService = dealService;
    }

    /** One transaction per deal, so that one failure does not hold up the others. */
    @Scheduled(initialDelayString = "PT3M", fixedDelayString = "PT10M")
    public void run() {
        LocalDateTime now = ItemCalendar.now();
        dealRepository.findForgotten(now, now.toLocalDate(), now.minusDays(DealService.DAYS_TO_SELL))
                .forEach(id -> attempt(id, () -> dealService.expire(id)));
        dealRepository.findOfClosedAccounts().forEach(id -> attempt(id, () -> dealService.cancelOfClosedAccount(id)));
        // In the morning, as it is about today
        if (now.getHour() >= 7) {
            dealRepository.findToRemind(now.toLocalDate()).forEach(id -> attempt(id, () -> dealService.remind(id)));
        }
    }

    private void attempt(UUID dealId, Runnable step) {
        try {
            step.run();
        } catch (RuntimeException e) {
            log.error("Could not update deal {}", dealId, e);
        }
    }
}
