package com.farmabook.farmAbook.market.dto;

import java.math.BigDecimal;

public record RegionDemandDTO(String districtName, String stateName, long orders, BigDecimal quantity) {
}
