package com.farmabook.farmAbook.booking.dto;

import com.farmabook.farmAbook.booking.enums.OfferingStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** The provider's own profile. Before it is saved the first time only name and phone are filled in, from the account. */
public record MyServicesDTO(
        boolean exists,
        String name,
        String phone,
        String about,
        String pincode,
        String place,
        String district,
        Short radiusKm,
        List<LocalDate> daysOff,
        List<Offering> offerings) {

    public record Offering(
            UUID id,
            String typeCode,
            String typeName,
            OfferingStatus status,
            String statusNote,
            String licenceNumber,
            int machines,
            boolean open,
            BigDecimal rating,
            int ratingCount,
            int jobsDone,
            List<WorkPriceDTO> prices,
            List<Slot> slots) {
    }

    public record Slot(short weekday, LocalTime start, LocalTime end) {
    }
}
