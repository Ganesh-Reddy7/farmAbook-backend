package com.farmabook.farmAbook.livestock.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/** One of the own animals for somebody who wants such an animal. */
public record OfferDTO(@NotNull(message = "Please choose an animal") UUID animalId, @Size(max = 500) String note) {
}
