//package com.farmabook.farmAbook.location.config;
//
//import com.github.benmanes.caffeine.cache.Caffeine;
//import org.springframework.cache.CacheManager;
//import org.springframework.cache.caffeine.CaffeineCacheManager;
//import org.springframework.context.annotation.Bean;
//import org.springframework.context.annotation.Configuration;
//
//import java.util.concurrent.TimeUnit;
//
//@Configuration
//public class LocationCacheConfig {
//
//    @Bean
//    public CacheManager cacheManager() {
//        CaffeineCacheManager cacheManager = new CaffeineCacheManager(
//                "states", "districts", "subDistricts", "villages","cropCategories", "cropsByCategory"
//        );
//        cacheManager.setCaffeine(
//                Caffeine.newBuilder()
//                        .expireAfterWrite(24, TimeUnit.HOURS)
//                        .maximumSize(10_000)
//                        .recordStats() // enables hit-rate/eviction metrics via Actuator/Micrometer
//        );
//        return cacheManager;
//    }
//}