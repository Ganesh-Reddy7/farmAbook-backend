package com.farmabook.farmAbook.booking.dto;

import com.farmabook.farmAbook.booking.enums.ServiceEventType;

import java.time.LocalDateTime;
import java.util.List;

public record BookingDetailDTO(BookingDTO booking, List<Step> steps, ReviewDTO review) {

    public record Step(ServiceEventType type, String person, LocalDateTime at) {
    }
}
