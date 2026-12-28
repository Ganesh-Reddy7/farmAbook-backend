package com.farmabook.farmAbook.tractor.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Loads the diesel prices of the day. Without them the older ones stay. */
@Slf4j
@Component
public class DieselImportJob {

    private final DieselFeedClient feed;
    private final DieselPriceStore store;

    public DieselImportJob(DieselFeedClient feed, DieselPriceStore store) {
        this.feed = feed;
        this.store = store;
    }

    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "${diesel.feed.every:PT6H}")
    public void run() {
        if (!feed.isSetUp()) return;
        try {
            log.info("Saved {} diesel prices", store.save(feed.fetch()));
        } catch (RuntimeException e) {
            log.error("Diesel prices were not updated: {}", e.getMessage());
        }
    }
}
