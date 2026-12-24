package com.farmabook.farmAbook.market.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** {@code month} is the first day of it. */
public record MonthSalesDTO(LocalDate month, long orders, BigDecimal amount) {
}
