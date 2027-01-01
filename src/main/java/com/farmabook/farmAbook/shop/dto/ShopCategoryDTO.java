package com.farmabook.farmAbook.shop.dto;

/** @param licenceCode the licence it needs besides the registration of the shop, or null */
public record ShopCategoryDTO(String code, String name, String licenceCode, boolean hasExpiry, boolean poison,
                              boolean byEnquiry) {
}
