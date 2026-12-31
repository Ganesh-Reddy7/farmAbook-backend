package com.farmabook.farmAbook.exchange.dto;

/** Requests the owner has to answer, what is with others, what the user has of others. Reports are only for admins. */
public record ExchangeSummaryDTO(long toAnswer, long lentOut, long borrowed, long unread, long reports) {
}
