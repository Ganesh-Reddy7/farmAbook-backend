package com.farmabook.farmAbook.booking.dto;

import com.farmabook.farmAbook.booking.entity.ServiceWork;
import com.farmabook.farmAbook.booking.enums.PriceUnit;

public record ServiceWorkDTO(String code, String name, PriceUnit unit) {

    public static ServiceWorkDTO of(ServiceWork work) {
        return new ServiceWorkDTO(work.getCode(), work.getName().text(), work.getUnit());
    }
}
