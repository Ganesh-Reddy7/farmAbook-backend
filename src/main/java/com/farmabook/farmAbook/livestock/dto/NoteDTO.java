package com.farmabook.farmAbook.livestock.dto;

import jakarta.validation.constraints.Size;

public record NoteDTO(@Size(max = 300) String note) {
}
