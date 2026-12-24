package com.farmabook.farmAbook.market.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The reason of an admin's decision. */
public record NoteDTO(@NotBlank(message = "Reason is required") @Size(max = 300) String note) {
}
