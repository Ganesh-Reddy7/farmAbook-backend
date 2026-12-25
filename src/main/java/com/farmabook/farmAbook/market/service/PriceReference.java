package com.farmabook.farmAbook.market.service;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

/** Prices of a crop outside the E-Market, in rupees per quintal. The mandi module provides them. */
public interface PriceReference {

    /** Recent prices in a state, or in all of India without one. */
    Optional<Figures> find(UUID cropId, UUID stateId);

    record Figures(BigDecimal low, BigDecimal middle, BigDecimal high, long samples) {
    }
}
