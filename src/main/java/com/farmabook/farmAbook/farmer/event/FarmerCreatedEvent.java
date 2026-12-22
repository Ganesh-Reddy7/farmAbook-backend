package com.farmabook.farmAbook.farmer.event;

import com.farmabook.farmAbook.farmer.entity.Farmer;

/** Published after a new Farmer row is saved, inside the same transaction. */
public record FarmerCreatedEvent(Farmer farmer) {
}
