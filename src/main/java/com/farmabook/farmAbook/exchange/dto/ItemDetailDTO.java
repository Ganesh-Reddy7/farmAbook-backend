package com.farmabook.farmAbook.exchange.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** PIN code, place and status note are only for the owner. [myDealId] is an open deal of the user about it. */
public record ItemDetailDTO(
        ItemDTO item,
        boolean mine,
        boolean needsPapers,
        String description,
        Short boughtYear,
        BigDecimal deposit,
        int freeForSale,
        String ownerName,
        BigDecimal ownerRating,
        long ownerRatings,
        List<ReviewDTO> reviews,
        List<UUID> photoIds,
        UUID myDealId,
        String pincode,
        String place,
        String statusNote) {
}
