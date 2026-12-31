package com.farmabook.farmAbook.exchange.dto;

import com.farmabook.farmAbook.exchange.entity.ExchangeRating;

import java.time.LocalDateTime;

public record ReviewDTO(String name, int stars, String comment, boolean byOwner, LocalDateTime createdAt) {

    public static ReviewDTO of(ExchangeRating r) {
        return new ReviewDTO(r.getRaterName(), r.getStars(), r.getComment(), r.getByOwner(), r.getCreatedAt());
    }
}
