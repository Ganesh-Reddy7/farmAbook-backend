package com.farmabook.farmAbook.ai.dto;

import com.farmabook.farmAbook.cultivation.enums.Season;
import com.farmabook.farmAbook.market.enums.OrderStatus;
import com.farmabook.farmAbook.tractor.enums.EquipmentType;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** A crop, a year, an expense, a loan, equipment, an order or a mandi price. Has only what the topic needs. */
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
        BigDecimal interest,
        /** What is open with a person. */
        Kind kind,
        EquipmentType equipmentType,
        Integer jobs,
        /** Not paid by the client yet. */
        BigDecimal due,
        /** In quintals. */
        BigDecimal quantity,
        OrderStatus orderStatus,
        /** Mandi prices per quintal. The amount is the average. */
        BigDecimal lowest,
        BigDecimal highest,
        BigDecimal change,
        Long markets) {

    public enum Kind { WAGES, LOAN_TAKEN, LOAN_GIVEN, TRACTOR }
}
