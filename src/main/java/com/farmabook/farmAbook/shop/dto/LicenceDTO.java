package com.farmabook.farmAbook.shop.dto;

import com.farmabook.farmAbook.shop.enums.LicenceStatus;

import java.time.LocalDate;

/** The status is null when it was not sent yet. Active: farmers see its products now. */
public record LicenceDTO(
        String typeCode,
        String name,
        String number,
        LocalDate validUntil,
        LicenceStatus status,
        String statusNote,
        boolean active) {
}
