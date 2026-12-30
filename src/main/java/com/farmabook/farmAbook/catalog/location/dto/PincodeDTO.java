package com.farmabook.farmAbook.catalog.location.dto;

import com.farmabook.farmAbook.catalog.location.entity.Pincode;

public record PincodeDTO(String pincode, String place, String district, String state) {

    public static PincodeDTO of(Pincode p) {
        return new PincodeDTO(p.getPincode(), p.getPlace(), p.getDistrict(), p.getState());
    }
}
