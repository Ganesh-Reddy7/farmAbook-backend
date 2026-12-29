package com.farmabook.farmAbook.weather.service;

import com.farmabook.farmAbook.common.exception.BusinessRuleException;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;

/** Keeps forecasts for an hour, so farmers near each other share one and the free service is not asked too often. */
@Slf4j
@Component
public class ForecastStore {

    private static final Duration FRESH = Duration.ofHours(1);

    /** An older forecast is better than none while the service cannot be reached. */
    private static final Duration USABLE = Duration.ofHours(12);
    private static final Duration PAUSE = Duration.ofMinutes(2);

    private record Spot(double latitude, double longitude) {
    }

    private final WeatherFeedClient feed;
    private final Cache<Spot, Forecast> forecasts = Caffeine.newBuilder()
            .expireAfterWrite(USABLE).maximumSize(2_000).build();
    private volatile LocalDateTime tryAgainAt = LocalDateTime.MIN;

    public ForecastStore(WeatherFeedClient feed) {
        this.feed = feed;
    }

    Forecast get(double latitude, double longitude) {
        // The models see squares of about ten kilometres
        Spot spot = new Spot(Math.round(latitude * 20) / 20.0, Math.round(longitude * 20) / 20.0);
        Forecast known = forecasts.getIfPresent(spot);
        LocalDateTime now = LocalDateTime.now(WeatherService.INDIA);
        if (known != null && known.loadedAt().plus(FRESH).isAfter(now)) return known;
        if (now.isAfter(tryAgainAt)) {
            try {
                Forecast loaded = feed.fetch(spot.latitude(), spot.longitude());
                forecasts.put(spot, loaded);
                return loaded;
            } catch (RuntimeException e) {
                tryAgainAt = now.plus(PAUSE);
                // Not the message: it can contain the address with the position and the key
                log.warn("The weather was not loaded: {}", e.getClass().getSimpleName());
            }
        }
        if (known == null) throw new BusinessRuleException("The weather is not available right now");
        return known;
    }
}
