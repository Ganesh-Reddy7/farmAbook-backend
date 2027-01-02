package com.farmabook.farmAbook.livestock.dto;

import com.farmabook.farmAbook.livestock.entity.LivestockRating;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** How others rated a user. The average is null without any rating. */
public record RatingsDTO(BigDecimal average, long count, List<Review> reviews) {

    public record Review(String name, int stars, String comment, LocalDateTime createdAt) {

        public static Review of(LivestockRating r) {
            return new Review(r.getRaterName(), r.getStars(), r.getComment(), r.getCreatedAt());
        }
    }
}
