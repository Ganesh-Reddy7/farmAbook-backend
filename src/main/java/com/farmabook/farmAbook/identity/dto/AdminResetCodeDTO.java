package com.farmabook.farmAbook.identity.dto;

import java.time.LocalDate;

/** A code to read out, with what the admin asks the caller first. */
public record AdminResetCodeDTO(String username, String email, LocalDate memberSince, String code, int validMinutes) {

    @Override
    public String toString() {
        return "AdminResetCodeDTO"; // The code must not get into logs
    }
}
