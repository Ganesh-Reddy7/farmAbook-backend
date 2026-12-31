package com.farmabook.farmAbook.exchange.service;

import java.time.LocalDate;
import java.util.UUID;

/** What owners do with their items themselves. Implemented by the modules that plan work with such things. */
public interface ItemPlans {

    /** Whether the owner needs the item on one of these days. */
    boolean isNeeded(UUID itemId, LocalDate from, LocalDate to);
}
