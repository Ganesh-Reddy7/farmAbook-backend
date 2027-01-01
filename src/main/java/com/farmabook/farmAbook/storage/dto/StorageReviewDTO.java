package com.farmabook.farmAbook.storage.dto;

import com.farmabook.farmAbook.storage.entity.StorageRating;

import java.time.LocalDateTime;

public record StorageReviewDTO(String name, int stars, String comment, LocalDateTime createdAt) {

    public static StorageReviewDTO of(StorageRating r) {
        return new StorageReviewDTO(r.getFarmerName(), r.getStars(), r.getComment(), r.getCreatedAt());
    }
}
