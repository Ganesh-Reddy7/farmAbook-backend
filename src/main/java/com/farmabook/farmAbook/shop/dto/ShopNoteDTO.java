package com.farmabook.farmAbook.shop.dto;

import jakarta.validation.constraints.Size;

public record ShopNoteDTO(@Size(max = 300) String note) {
}
