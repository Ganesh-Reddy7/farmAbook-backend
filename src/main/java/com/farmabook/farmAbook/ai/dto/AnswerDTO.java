package com.farmabook.farmAbook.ai.dto;

import com.farmabook.farmAbook.ai.enums.Topic;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;

import java.math.BigDecimal;
import java.util.List;

/** The figures of an answer. The app writes the sentences, so that they are right in every language. */
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AnswerDTO(
        Topic topic,
        /** The year the financial year starts in. Null for all years, or when the topic has no year. */
        Integer year,
        /** True when the figures are only of the crops in the rows, because the question named them. */
        Boolean onlyTheseCrops,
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
        List<AnswerRowDTO> rows) {
}
