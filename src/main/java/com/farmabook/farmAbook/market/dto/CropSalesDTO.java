package com.farmabook.farmAbook.market.dto;

import java.math.BigDecimal;

public record CropSalesDTO(String cropName, String cropDisplayName, BigDecimal quantity, BigDecimal amount,
                           BigDecimal averagePrice) {
}
