package com.farmabook.farmAbook.shop.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

public record ShopDetailDTO(
        ShopCardDTO shop,
        boolean mine,
        String about,
        String phone,
        String pincode,
        String place,
        LocalTime opensAt,
        LocalTime closesAt,
        Short closedWeekday,
        BigDecimal deliveryCharge,
        BigDecimal freeFrom,
        List<Licence> licences,
        List<Review> reviews) {

    /** Farmers can check the number, so it is shown to them too. */
    public record Licence(String name, String number) {
    }

    public record Review(String name, int stars, String comment, LocalDateTime createdAt) {
    }
}
