package com.farmabook.farmAbook.exchange.dto;

import com.farmabook.farmAbook.exchange.enums.ExchangeEventType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Pincode and place are null for the other side until the owner agreed. */
public record DealDetailDTO(
        DealDTO deal,
        String region,
        String pincode,
        String place,
        boolean needsPapers,
        String note,
        String reasonNote,
        BigDecimal personRating,
        long personRatings,
        boolean rated,
        List<ReviewDTO> reviews,
        List<Step> steps) {

    public record Step(ExchangeEventType type, LocalDateTime at) {
    }
}
