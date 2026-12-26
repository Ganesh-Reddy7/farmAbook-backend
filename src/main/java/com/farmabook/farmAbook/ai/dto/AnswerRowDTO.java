package com.farmabook.farmAbook.ai.dto;

import com.farmabook.farmAbook.cultivation.enums.Season;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** A crop, a year, an unpaid expense or a loan. Has only what the topic needs. */
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AnswerRowDTO(
        String cropName,
        String cropDisplayName,
        /** Description of the expense, or the person of the loan. */
        String name,
        /** Workers who are not paid yet. */
        List<String> workers,
        Integer year,
        Season season,
        BigDecimal area,
        LocalDate date,
        BigDecimal spent,
        BigDecimal earned,
        BigDecimal profit,
        BigDecimal amount,
        BigDecimal interest) {
}
