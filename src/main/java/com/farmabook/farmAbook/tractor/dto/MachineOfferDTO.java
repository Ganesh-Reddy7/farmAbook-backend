package com.farmabook.farmAbook.tractor.dto;

import java.util.UUID;

/** A tractor or equipment that is offered in Rent & Buy as this item. */
public record MachineOfferDTO(UUID itemId, Long tractorId, UUID equipmentId) {
}
