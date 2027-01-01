package com.farmabook.farmAbook.storage.dto;

import java.time.LocalDateTime;

/** For the check by an admin. */
public record StorageReviewItemDTO(
        StorageDetailDTO detail,
        String licenceName,
        LocalDateTime submittedAt) {
}
