package com.farmabook.farmAbook.ai.service;

import com.farmabook.farmAbook.ai.dto.AnswerDTO;
import com.farmabook.farmAbook.ai.dto.AnswerRowDTO;
import com.farmabook.farmAbook.ai.enums.Topic;
import com.farmabook.farmAbook.tractor.dto.EquipmentDTO;
import com.farmabook.farmAbook.tractor.dto.TractorActivityDTO;
import com.farmabook.farmAbook.tractor.dto.TractorExpenseDTO;
import com.farmabook.farmAbook.tractor.enums.EquipmentType;
import com.farmabook.farmAbook.tractor.service.TractorActivityService;
import com.farmabook.farmAbook.tractor.service.TractorEquipmentService;
import com.farmabook.farmAbook.tractor.service.TractorExpenseService;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** What the tractor and its equipment earn and cost. */
@Component
class TractorAnswers {

    private static final int MAX_ROWS = 20;

    /** Words for each type, in the languages of the app and in English letters. */
    private static final Map<EquipmentType, Set<String>> WORDS = Map.of(
            EquipmentType.CULTIVATOR, Set.of("cultivator", "కల్టివేటర్", "कल्टीवेटर"),
            EquipmentType.ROTAVATOR, Set.of("rotavator", "rotovator", "rotary", "రోటావేటర్", "రోటవేటర్", "रोटावेटर", "रोटरी"),
            EquipmentType.PLOUGH, Set.of("plough", "plow", "నాగలి", "nagali"),
            EquipmentType.SEED_DRILL, Set.of("seed drill", "seeder", "విత్తన గొర్రు", "सीड ड्रिल"),
            EquipmentType.TRAILER, Set.of("trailer", "trolley", "trolly", "ట్రైలర్", "ట్రాలీ", "ట్రాలి", "ट्रेलर", "ट्रॉली"),
            EquipmentType.HARVESTER, Set.of("harvester", "హార్వెస్టర్", "हार्वेस्टर"),
            EquipmentType.SPRAYER, Set.of("sprayer", "స్ప్రేయర్", "स्प्रेयर"),
            EquipmentType.LEVELLER, Set.of("leveller", "leveler", "లెవెలర్", "लेवलर"));

    private final TractorActivityService activities;
    private final TractorExpenseService expenses;
    private final TractorEquipmentService equipment;
    private final QuestionReader reader;

    TractorAnswers(TractorActivityService activities, TractorExpenseService expenses,
                   TractorEquipmentService equipment, QuestionReader reader) {
        this.activities = activities;
        this.expenses = expenses;
        this.equipment = equipment;
        this.reader = reader;
    }

    List<TractorActivityDTO> work(UUID userId, Long farmerId) {
        return activities.getActivitiesByFarmer(userId, farmerId);
    }

    /** The farmer's equipment that the question names. */
    Set<UUID> named(UUID userId, String question) {
        return equipment.getMine(userId).stream().filter(e -> isNamed(question, e)).map(EquipmentDTO::id)
                .collect(Collectors.toSet());
    }

    private boolean isNamed(String question, EquipmentDTO e) {
        return reader.hasWord(question, WORDS.getOrDefault(e.type(), Set.of()))
                || e.name() != null && e.name().length() >= 3 && reader.hasWord(question, Set.of(e.name()));
    }

    /** @param range null for all years */
    AnswerDTO tractor(UUID userId, Long farmerId, AnswerDTO.AnswerDTOBuilder answer, DateRange range) {
        List<TractorActivityDTO> work = work(userId, farmerId).stream()
                .filter(a -> range == null || range.has(a.getActivityDate())).toList();
        List<TractorExpenseDTO> costs = costs(userId, farmerId, range);
        List<TractorExpenseDTO> fuel = costs.stream().filter(e -> "fuel".equalsIgnoreCase(e.getType())).toList();
        BigDecimal earned = Money.sum(work, TractorActivityDTO::getAmountEarned);
        BigDecimal spent = Money.sum(costs, TractorExpenseDTO::getCost);
        // Who still has to pay for this work
        Map<String, List<TractorActivityDTO>> open = work.stream()
                .filter(a -> a.getAmountRemaining() != null && a.getAmountRemaining() > 0)
                .collect(Collectors.groupingBy(a -> a.getClientName() == null ? "" : a.getClientName().trim()));
        return answer.topic(Topic.TRACTOR).earned(earned).spent(spent).profit(earned.subtract(spent))
                .received(Money.sum(work, TractorActivityDTO::getAmountPaid))
                .due(Money.sum(work, TractorActivityDTO::getAmountRemaining))
                .jobs(work.size()).acres(Money.sum(work, TractorActivityDTO::getAcresWorked))
                .fuelCost(Money.sum(fuel, TractorExpenseDTO::getCost)).litres(Money.sum(fuel, TractorExpenseDTO::getLitres))
                .rows(open.entrySet().stream().map(e -> AnswerRowDTO.builder().name(e.getKey())
                                .due(Money.sum(e.getValue(), TractorActivityDTO::getAmountRemaining)).build())
                        .sorted(Comparator.comparing(AnswerRowDTO::due).reversed()).limit(MAX_ROWS).toList())
                .build();
    }

    /** One row for each piece, the best first. Its costs are only those entered for it, without the diesel. */
    AnswerDTO equipment(UUID userId, Long farmerId, AnswerDTO.AnswerDTOBuilder answer, DateRange range, Set<UUID> only) {
        Map<UUID, List<TractorActivityDTO>> work = work(userId, farmerId).stream()
                .filter(a -> a.getEquipmentId() != null && (range == null || range.has(a.getActivityDate())))
                .collect(Collectors.groupingBy(TractorActivityDTO::getEquipmentId));
        Map<UUID, List<TractorExpenseDTO>> costs = costs(userId, farmerId, range).stream()
                .filter(e -> e.getEquipmentId() != null)
                .collect(Collectors.groupingBy(TractorExpenseDTO::getEquipmentId));
        return answer.topic(Topic.EQUIPMENT).rows(equipment.getMine(userId).stream()
                .filter(e -> only.isEmpty() || only.contains(e.id()))
                .map(e -> row(e, work.getOrDefault(e.id(), List.of()), costs.getOrDefault(e.id(), List.of())))
                .sorted(Comparator.comparing(AnswerRowDTO::profit).reversed()).toList()).build();
    }

    private AnswerRowDTO row(EquipmentDTO e, List<TractorActivityDTO> work, List<TractorExpenseDTO> costs) {
        BigDecimal earned = Money.sum(work, TractorActivityDTO::getAmountEarned);
        BigDecimal spent = Money.sum(costs, TractorExpenseDTO::getCost);
        return AnswerRowDTO.builder().equipmentType(e.type()).name(e.name()).jobs(work.size())
                .area(Money.sum(work, TractorActivityDTO::getAcresWorked)).earned(earned).spent(spent)
                .profit(earned.subtract(spent)).due(Money.sum(work, TractorActivityDTO::getAmountRemaining)).build();
    }

    private List<TractorExpenseDTO> costs(UUID userId, Long farmerId, DateRange range) {
        return expenses.getExpensesByFarmer(userId, farmerId).stream()
                .filter(e -> range == null || range.has(e.getExpenseDate())).toList();
    }
}
