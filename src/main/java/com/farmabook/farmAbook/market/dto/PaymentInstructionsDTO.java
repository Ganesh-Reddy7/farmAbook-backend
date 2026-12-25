package com.farmabook.farmAbook.market.dto;

import java.math.BigDecimal;

/** Where the buyer sends the money. {@code upiId} is null while the server has none set up. */
public record PaymentInstructionsDTO(String upiId, String payeeName, BigDecimal amount) {
}
