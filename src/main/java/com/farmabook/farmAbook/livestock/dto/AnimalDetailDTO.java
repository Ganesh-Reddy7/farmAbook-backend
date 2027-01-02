package com.farmabook.farmAbook.livestock.dto;

import com.farmabook.farmAbook.livestock.enums.RaisedFor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * PIN code, place and status note are only for the owner, the ear tag also for who the seller agreed with.
 * [myRequestId] is an open request of the user about it.
 */
public record AnimalDetailDTO(
        AnimalDTO animal,
        boolean mine,
        String breedCode,
        Short calvings,
        boolean trained,
        BigDecimal weightKg,
        RaisedFor raisedFor,
        Boolean vaccinated,
        LocalDate vaccinatedOn,
        String healthNote,
        boolean hasEarTag,
        String earTag,
        String description,
        boolean rearingOnly,
        String ownerName,
        RatingsDTO ownerRatings,
        List<UUID> photoIds,
        UUID myRequestId,
        String pincode,
        String place,
        String statusNote) {
}
