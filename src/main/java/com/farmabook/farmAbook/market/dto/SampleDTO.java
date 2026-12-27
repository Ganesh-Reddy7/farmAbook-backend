package com.farmabook.farmAbook.market.dto;

import com.farmabook.farmAbook.market.enums.BuyerType;
import com.farmabook.farmAbook.market.enums.SampleStatus;

import java.time.LocalDateTime;
import java.util.UUID;

/** The details of the buyer are only for the farmer who sends the sample, and gone if the farmer declines. */
public record SampleDTO(
        UUID id,
        ListingDTO listing,
        PersonDTO buyer,
        String address,
        String buyerPhone,
        BuyerType buyerType,
        String buyerDistrict,
        String buyerState,
        SampleStatus status,
        LocalDateTime createdAt) {
}
