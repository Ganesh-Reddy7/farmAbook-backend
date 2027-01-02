package com.farmabook.farmAbook.livestock.dto;

import com.farmabook.farmAbook.livestock.enums.LivestockEventType;

import java.time.LocalDateTime;
import java.util.List;

/** PIN code, place and ear tag are null for the buyer until the request was accepted. */
public record RequestDetailDTO(
        RequestDTO request,
        String region,
        String pincode,
        String place,
        String earTag,
        boolean rearingOnly,
        String note,
        String reasonNote,
        List<Step> steps) {

    public record Step(LivestockEventType type, LocalDateTime at) {
    }
}
