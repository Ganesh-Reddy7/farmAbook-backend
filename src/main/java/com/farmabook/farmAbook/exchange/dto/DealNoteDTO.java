package com.farmabook.farmAbook.exchange.dto;

import jakarta.validation.constraints.Size;

/** Why it is declined or cancelled, optional. */
public record DealNoteDTO(@Size(max = 300) String note) {
}
