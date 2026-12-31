package com.farmabook.farmAbook.tractor.dto;

import java.util.UUID;

/** What was rented out in a finished deal, and whether the rent is already in the returns. */
public record MachineRentDTO(Long tractorId, UUID equipmentId, boolean returnSaved) {
}
