package com.farmabook.farmAbook.booking.dto;

import com.farmabook.farmAbook.booking.entity.Trip;

import java.math.BigDecimal;

/** Where goods go and what they are. The lowest charge can be missing. */
public record TripDTO(
        String toPincode,
        String toPlace,
        String toDistrict,
        String goods,
        BigDecimal loadQuintals,
        BigDecimal minCharge) {

    public static TripDTO of(Trip trip) {
        return trip == null ? null : new TripDTO(trip.getToPincode().getPincode(), trip.getToPlace(),
                trip.getToPincode().getDistrict(), trip.getGoods(), trip.getLoadQuintals(), trip.getMinCharge());
    }
}
