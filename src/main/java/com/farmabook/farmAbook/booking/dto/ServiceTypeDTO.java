package com.farmabook.farmAbook.booking.dto;

import java.util.List;

/** A service that can be booked, with its kinds of work. Names are in the language of the request. */
public record ServiceTypeDTO(
        String code,
        String name,
        String about,
        String licence,
        List<TimeDTO> defaultSlots,
        List<ServiceWorkDTO> works) {
}
