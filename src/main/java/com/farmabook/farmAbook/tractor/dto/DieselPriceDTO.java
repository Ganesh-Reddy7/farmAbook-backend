package com.farmabook.farmAbook.tractor.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Rupees per litre. The place (a district, or a state when the district has no price of its own) and the date are
 * only there for AREA.
 */
public record DieselPriceDTO(BigDecimal perLitre, Source source, String place, LocalDate date) {

    /** Price of the area of the farmer, else what they last paid, else a usual price. */
    public enum Source { AREA, OWN, USUAL }
}
