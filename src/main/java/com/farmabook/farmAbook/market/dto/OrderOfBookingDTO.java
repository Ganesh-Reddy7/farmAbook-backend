package com.farmabook.farmAbook.market.dto;

import java.util.UUID;

/** The order a vehicle was booked for. */
public record OrderOfBookingDTO(UUID id, long orderNumber) {
}
