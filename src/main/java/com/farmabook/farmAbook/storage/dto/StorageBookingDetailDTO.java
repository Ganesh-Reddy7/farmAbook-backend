package com.farmabook.farmAbook.storage.dto;

import com.farmabook.farmAbook.storage.enums.StorageEventType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/** [due] is the proposal for the end: every month that has begun counts. The owner can change it. */
public record StorageBookingDetailDTO(
        StorageBookingDTO booking,
        String pincode,
        String place,
        LocalTime opensAt,
        LocalTime closesAt,
        String lot,
        LocalDateTime storedAt,
        Integer extraMonths,
        BigDecimal due,
        String note,
        String reasonNote,
        boolean rated,
        List<Withdrawal> withdrawals,
        List<Step> steps) {

    public record Withdrawal(BigDecimal quantity, String note, LocalDateTime at) {
    }

    public record Step(StorageEventType type, LocalDateTime at) {
    }
}
