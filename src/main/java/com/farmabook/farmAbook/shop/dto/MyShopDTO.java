package com.farmabook.farmAbook.shop.dto;

import java.util.List;

/** The shop is null before it was saved the first time. The licences have every type, also those not sent yet. */
public record MyShopDTO(ShopDetailDTO shop, List<LicenceDTO> licences) {
}
