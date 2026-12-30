package com.farmabook.farmAbook.booking.dto;

import com.farmabook.farmAbook.booking.entity.ServiceRating;

import java.time.LocalDateTime;

public record ReviewDTO(String farmerName, short stars, String comment, LocalDateTime createdAt) {

    public static ReviewDTO of(ServiceRating r) {
        return new ReviewDTO(r.getFarmerName(), r.getStars(), r.getComment(), r.getCreatedAt());
    }
}
