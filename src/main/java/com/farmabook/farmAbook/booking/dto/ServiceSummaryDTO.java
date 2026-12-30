package com.farmabook.farmAbook.booking.dto;

import java.math.BigDecimal;

/** Figures of the user as farmer and, when there is a profile, as provider. */
public record ServiceSummaryDTO(long openBookings, long unread, Provider provider, long waitingForAdmin) {

    public record Provider(long requests, long today, long upcoming, long jobsThisMonth, BigDecimal earnedThisMonth,
                           BigDecimal unpaidThisMonth) {
    }
}
