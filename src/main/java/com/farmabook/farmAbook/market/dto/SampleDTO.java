package com.farmabook.farmAbook.market.dto;

import com.farmabook.farmAbook.market.enums.SampleStatus;

import java.time.LocalDateTime;
import java.util.UUID;

/** The address is only sent to the farmer who has to send the sample. */
public record SampleDTO(
        UUID id,
        ListingDTO listing,
        PersonDTO buyer,
        String address,
        String buyerPhone,
        SampleStatus status,
        LocalDateTime createdAt) {
}
