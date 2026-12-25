package com.farmabook.farmAbook.mandi.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Loads the prices of the day several times, because the markets report at different hours. */
@Slf4j
@Component
public class MandiImportJob {

    private static final int PAGE = 1000;
    private static final int MAX_PAGES = 100;

    private final MandiFeedClient feed;
    private final PriceImportService importService;

    public MandiImportJob(MandiFeedClient feed, PriceImportService importService) {
        this.feed = feed;
        this.importService = importService;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void checkSetup() {
        if (!feed.isSetUp()) {
            log.warn("Mandi prices are not updated: DATA_GOV_API_KEY is not set");
        }
    }

    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "${mandi.feed.every:PT2H}")
    public void run() {
        if (!feed.isSetUp()) {
            return;
        }
        int saved = 0;
        try {
            int offset = 0;
            for (int i = 0; i < MAX_PAGES; i++) {
                MandiFeedClient.FeedPage page = feed.fetch(offset, PAGE);
                if (page.rows() == 0) {
                    break;
                }
                saved += importService.save(page.prices());
                // Some keys get fewer rows than asked for
                offset += page.rows();
                if (offset >= page.total()) {
                    break;
                }
            }
            log.info("Saved {} mandi prices", saved);
        } catch (RuntimeException e) {
            // The next run starts from the beginning again
            log.error("Mandi import stopped after {} prices: {}", saved, e.getMessage());
        }
    }
}
