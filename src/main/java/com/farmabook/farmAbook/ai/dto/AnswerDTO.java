package com.farmabook.farmAbook.ai.dto;

import com.farmabook.farmAbook.ai.enums.Topic;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** The figures of an answer. The app writes the sentences, so that they are right in every language. */
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AnswerDTO(
        Topic topic,
        /** The year the financial year starts in. Null for all years, or when the topic has no year. */
        Integer year,
        /** Set instead of the year when the question names days, weeks or months. */
        LocalDate from,
        LocalDate to,
        /** True when the figures are only of the crops in the rows, because the question named them. */
        Boolean onlyTheseCrops,
        /** True when the lowest crop was asked for, which is then the first row. */
        Boolean lowestFirst,
        /** Set when the question is about a crop without records. There are no figures then. */
        String missingCrop,
        String missingCropDisplayName,
        BigDecimal spent,
        BigDecimal earned,
        BigDecimal profit,
        /** Not paid yet, of all years. */
        BigDecimal unpaid,
        /** Loans taken and not repaid, without and with interest until today. */
        BigDecimal owed,
        BigDecimal owedInterest,
        /** Loans given and not returned yet. */
        BigDecimal lent,
        BigDecimal lentInterest,
        /** Work of the tractor: what clients paid already and what they still have to pay. */
        BigDecimal received,
        BigDecimal due,
        Integer jobs,
        BigDecimal acres,
        BigDecimal fuelCost,
        BigDecimal litres,
        /** The person asked for, as written in the records, and the wages they already got. */
        String person,
        BigDecimal paid,
        /** The state of the mandi prices. Null for the whole country. */
        String place,
        /** What waits in the E-Market. */
        Long onSale,
        Long offersToAnswer,
        Long ordersToDo,
        BigDecimal moneyComing,
        List<AnswerRowDTO> rows) {
}
