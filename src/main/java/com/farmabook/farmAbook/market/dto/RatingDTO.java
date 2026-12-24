package com.farmabook.farmAbook.market.dto;

import com.farmabook.farmAbook.market.entity.MarketRating;

import java.time.LocalDateTime;

public record RatingDTO(int stars, String comment, String buyerName, LocalDateTime createdAt) {

    public static RatingDTO of(MarketRating rating) {
        return new RatingDTO(rating.getStars(), rating.getComment(), rating.getBuyer().getDisplayName(),
                rating.getCreatedAt());
    }
}
