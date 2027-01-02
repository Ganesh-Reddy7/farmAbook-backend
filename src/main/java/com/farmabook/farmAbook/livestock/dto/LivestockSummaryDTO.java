package com.farmabook.farmAbook.livestock.dto;

/** Reported listings only for admins. */
public record LivestockSummaryDTO(long toAnswer, long accepted, long unread, long reported) {
}
