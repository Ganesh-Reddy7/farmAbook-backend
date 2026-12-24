package com.farmabook.farmAbook.market.dto;

import com.farmabook.farmAbook.market.enums.BuyerType;
import com.farmabook.farmAbook.market.enums.VerificationStatus;

import java.math.BigDecimal;
import java.util.UUID;

/** The user's own profile. {@code exists} is false until it is saved the first time. */
public record MarketProfileDTO(
        boolean exists,
        boolean canSell,
        String displayName,
        BuyerType buyerType,
        String address,
        UUID stateId,
        String stateName,
        UUID districtId,
        String districtName,
        String upiId,
        VerificationStatus verificationStatus,
        String verificationNote,
        BigDecimal rating,
        int ratingCount) {
}
