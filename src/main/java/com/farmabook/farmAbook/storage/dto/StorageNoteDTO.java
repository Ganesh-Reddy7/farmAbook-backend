package com.farmabook.farmAbook.storage.dto;

import jakarta.validation.constraints.Size;

public record StorageNoteDTO(@Size(max = 300) String note) {
}
