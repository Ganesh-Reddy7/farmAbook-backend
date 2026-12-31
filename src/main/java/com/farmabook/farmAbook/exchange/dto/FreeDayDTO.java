package com.farmabook.farmAbook.exchange.dto;

import java.time.LocalDate;

/** So many pieces can be rented on this day. */
public record FreeDayDTO(LocalDate day, int free) {
}
