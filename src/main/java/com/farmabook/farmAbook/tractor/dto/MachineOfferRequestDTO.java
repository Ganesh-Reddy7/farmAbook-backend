package com.farmabook.farmAbook.tractor.dto;

import com.farmabook.farmAbook.exchange.dto.ItemRequestDTO;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/** Offers the own tractor or equipment, one of the two, in Rent & Buy. */
public record MachineOfferRequestDTO(Long tractorId, UUID equipmentId, @NotNull @Valid ItemRequestDTO item) {
}
