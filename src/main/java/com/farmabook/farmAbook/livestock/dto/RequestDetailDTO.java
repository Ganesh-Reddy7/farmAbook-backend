package com.farmabook.farmAbook.livestock.dto;

import com.farmabook.farmAbook.livestock.enums.LivestockEventType;

import java.time.LocalDateTime;
import java.util.List;

/**
 * PIN code, place and ear tag are null for the buyer until the request was accepted. [personRatings] has the stars of the
 * other side and the comments of both about this sale; [rated] says whether the user rated it already.
 */
public record RequestDetailDTO(
        RequestDTO request,
        String region,
        String pincode,
        String place,
        String earTag,
        boolean rearingOnly,
        String note,
        String reasonNote,
        RatingsDTO personRatings,
        boolean rated,
        List<Step> steps) {

    public record Step(LivestockEventType type, LocalDateTime at) {
    }
}
