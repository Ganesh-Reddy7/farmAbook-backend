package com.farmabook.farmAbook.market.dto;

import com.farmabook.farmAbook.market.entity.MarketProfile;

import java.math.BigDecimal;
import java.util.UUID;

/** What others see of a seller or buyer. */
public record PersonDTO(UUID id, String name, boolean verified, BigDecimal rating, int ratingCount) {

    public static PersonDTO of(MarketProfile profile) {
        return new PersonDTO(profile.getUserId(), profile.getDisplayName(), profile.isVerified(),
                profile.getRating(), profile.getRatingCount());
    }
}
