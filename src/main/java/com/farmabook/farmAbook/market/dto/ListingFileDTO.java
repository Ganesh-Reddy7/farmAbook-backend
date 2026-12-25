package com.farmabook.farmAbook.market.dto;

import com.farmabook.farmAbook.market.enums.ListingFileKind;

import java.util.UUID;

public record ListingFileDTO(UUID id, ListingFileKind kind) {
}
