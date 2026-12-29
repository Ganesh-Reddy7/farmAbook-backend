package com.farmabook.farmAbook.news.service;

import com.farmabook.farmAbook.news.entity.NewsSource;
import com.farmabook.farmAbook.news.repository.NewsSourceRepository;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

/** Reads all sources every hour. One that does not answer does not stop the others. */
@Slf4j
@Component
public class NewsImportJob {

    private final NewsSourceRepository sources;
    private final NewsFeedClient feed;
    private final NewsStore store;
    private final boolean enabled;

    public NewsImportJob(NewsSourceRepository sources, NewsFeedClient feed, NewsStore store,
                         @Value("${news.feed.enabled:true}") boolean enabled) {
        this.sources = sources;
        this.feed = feed;
        this.store = store;
        this.enabled = enabled;
    }

    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "${news.feed.every:PT1H}")
    public void run() {
        if (enabled) load();
    }

    public void load() {
        int saved = 0;
        for (NewsSource source : sources.findByEnabledTrueOrderByName()) {
            try {
                saved += store.save(source, feed.fetch(source), Instant.now());
            } catch (RuntimeException e) {
                log.warn("No news from {} ({}): {}", source.getName(), source.getLanguage(), e.getMessage());
            }
        }
        log.info("Saved {} news, deleted {} old ones", saved, store.deleteOld(Instant.now()));
    }
}
