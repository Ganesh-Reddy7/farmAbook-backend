package com.farmabook.farmAbook.ai.service;

import com.farmabook.farmAbook.ai.dto.AnswerDTO;
import com.farmabook.farmAbook.ai.dto.AnswerRowDTO;
import com.farmabook.farmAbook.ai.enums.Topic;
import com.farmabook.farmAbook.common.util.FinancialYear;
import com.farmabook.farmAbook.cultivation.dto.CropReturnDTO;
import com.farmabook.farmAbook.cultivation.dto.InvestmentDTO;
import com.farmabook.farmAbook.cultivation.service.CropReturnService;
import com.farmabook.farmAbook.cultivation.service.InvestmentService;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.IntStream;

/** Spending and earnings of some days or months. The reports of the other screens only know whole years. */
@Component
class PeriodAnswers {

    private static final int MAX_ROWS = 20;

    private final InvestmentService investments;
    private final CropReturnService returns;

    PeriodAnswers(InvestmentService investments, CropReturnService returns) {
        this.investments = investments;
        this.returns = returns;
    }

    /** @param crops English names of the crops asked for, empty for everything */
    AnswerDTO answer(UUID userId, Topic topic, DateRange range, Set<String> crops) {
        List<InvestmentDTO> spent = investments.getMyInvestments(userId).stream()
                .filter(i -> range.has(dateOf(i)) && (crops.isEmpty() || crops.contains(i.getCropName())))
                .sorted(Comparator.comparing(PeriodAnswers::dateOf).reversed()).toList();
        List<CropReturnDTO> earned = IntStream
                .rangeClosed(FinancialYear.of(range.from()).startYear(), FinancialYear.of(range.to()).startYear())
                .mapToObj(year -> returns.getReturnsByFinancialYear(userId, year)).flatMap(List::stream)
                .filter(r -> range.has(r.getDate()) && (crops.isEmpty() || crops.contains(r.getCropName())))
                .sorted(Comparator.comparing(CropReturnDTO::getDate).reversed()).toList();
        BigDecimal out = Money.sum(spent, InvestmentDTO::getAmount);
        BigDecimal in = Money.add(earned, CropReturnDTO::getAmount);
        return AnswerDTO.builder().topic(topic).from(range.from()).to(range.to())
                .onlyTheseCrops(crops.isEmpty() ? null : true)
                .spent(out).earned(in).profit(in.subtract(out))
                .rows(switch (topic) {
                    case SPENDING -> spent.stream().limit(MAX_ROWS).map(this::row).toList();
                    case EARNINGS -> earned.stream().limit(MAX_ROWS).map(this::row).toList();
                    default -> cropRows(spent, earned);
                }).build();
    }

    private AnswerRowDTO row(InvestmentDTO i) {
        return AnswerRowDTO.builder().cropName(i.getCropName()).cropDisplayName(i.getCropDisplayName())
                .name(i.getDescription()).date(dateOf(i)).amount(Money.of(i.getAmount())).build();
    }

    private AnswerRowDTO row(CropReturnDTO r) {
        return AnswerRowDTO.builder().cropName(r.getCropName()).cropDisplayName(r.getCropDisplayName())
                .name(r.getDescription()).date(r.getDate()).quantity(r.getQuantity()).amount(r.getAmount()).build();
    }

    /** Spending without a crop is only in the totals, as in the yearly answers. */
    private List<AnswerRowDTO> cropRows(List<InvestmentDTO> spent, List<CropReturnDTO> earned) {
        Set<String> names = new TreeSet<>();
        spent.stream().filter(i -> i.getCropName() != null).forEach(i -> names.add(i.getCropName()));
        earned.stream().filter(r -> r.getCropName() != null).forEach(r -> names.add(r.getCropName()));
        List<AnswerRowDTO> rows = new ArrayList<>();
        for (String name : names) {
            List<InvestmentDTO> in = spent.stream().filter(i -> name.equals(i.getCropName())).toList();
            List<CropReturnDTO> out = earned.stream().filter(r -> name.equals(r.getCropName())).toList();
            BigDecimal paid = Money.sum(in, InvestmentDTO::getAmount);
            BigDecimal got = Money.add(out, CropReturnDTO::getAmount);
            rows.add(AnswerRowDTO.builder().cropName(name)
                    .cropDisplayName(in.isEmpty() ? out.get(0).getCropDisplayName() : in.get(0).getCropDisplayName())
                    .spent(paid).earned(got).profit(got.subtract(paid)).build());
        }
        rows.sort(Comparator.comparing(AnswerRowDTO::profit).reversed());
        return rows;
    }

    private static LocalDate dateOf(InvestmentDTO i) {
        return i.getDate() == null ? null : LocalDate.parse(i.getDate());
    }
}
