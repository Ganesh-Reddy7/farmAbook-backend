package com.farmabook.farmAbook.tractor.dto;

import java.util.UUID;

/** Without an id the return has no equipment. */
public record ActivityEquipmentDTO(UUID equipmentId) {
}
