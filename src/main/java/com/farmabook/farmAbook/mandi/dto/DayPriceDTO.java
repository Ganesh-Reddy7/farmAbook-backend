package com.farmabook.farmAbook.mandi.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DayPriceDTO(LocalDate date, BigDecimal low, BigDecimal average, BigDecimal high) {
}
