package com.farmabook.farmAbook.storage.dto;

/** @param toReview storages that wait for an admin, 0 for others */
public record StorageSummaryDTO(long toAnswer, long stored, long unread, long toReview) {
}
