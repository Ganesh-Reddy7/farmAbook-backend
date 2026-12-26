package com.farmabook.farmAbook.ai.service;

import com.farmabook.farmAbook.ai.dto.AnswerDTO;
import com.farmabook.farmAbook.ai.dto.AnswerRowDTO;
import com.farmabook.farmAbook.ai.dto.AssistantStatusDTO;
import com.farmabook.farmAbook.ai.dto.QuestionDTO;
import com.farmabook.farmAbook.ai.enums.Topic;
import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;
import com.farmabook.farmAbook.catalog.crop.repository.CropMetaDataRepository;
import com.farmabook.farmAbook.catalog.crop.service.CropNameService;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.util.FinancialYear;
import com.farmabook.farmAbook.cultivation.dto.CropProfitDTO;
import com.farmabook.farmAbook.cultivation.dto.FinancialYearReportDTO;
import com.farmabook.farmAbook.cultivation.dto.InvestmentDTO;
import com.farmabook.farmAbook.cultivation.dto.WorkerDTO;
import com.farmabook.farmAbook.cultivation.service.CultivationReportService;
import com.farmabook.farmAbook.cultivation.service.InvestmentService;
import com.farmabook.farmAbook.cultivation.service.ParcelCropCycleService;
import com.farmabook.farmAbook.cultivation.service.WorkerService;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.loan.dto.LoanTransactionDTO;
import com.farmabook.farmAbook.loan.service.LoanService;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Answers questions of farmers about their own records. The AI only finds the topic of the question; every figure
 * comes from the services the other screens use, which check the owner. So an answer can be about something else than
 * was asked, but its figures are never made up.
 */
@Service
public class AssistantService {

    private static final int OLDEST = 49; // years back
    private static final int MAX_ROWS = 20;

    private final TopicFinder topicFinder;
    private final QuestionReader reader;
    private final FarmerAccessService farmerAccess;
    private final CultivationReportService reports;
    private final InvestmentService investments;
    private final WorkerService workers;
    private final ParcelCropCycleService cycles;
    private final LoanService loans;
    private final CropMetaDataRepository cropRepository;
    private final CropNameService cropNames;

    /** The AI answers one question after the other. More than this would wait too long. */
    private final Semaphore places = new Semaphore(4);
    private final Set<UUID> asking = ConcurrentHashMap.newKeySet();

    public AssistantService(TopicFinder topicFinder, QuestionReader reader, FarmerAccessService farmerAccess,
                            CultivationReportService reports, InvestmentService investments, WorkerService workers,
                            ParcelCropCycleService cycles, LoanService loans, CropMetaDataRepository cropRepository,
                            CropNameService cropNames) {
        this.topicFinder = topicFinder;
        this.reader = reader;
        this.farmerAccess = farmerAccess;
        this.reports = reports;
        this.investments = investments;
        this.workers = workers;
        this.cycles = cycles;
        this.loans = loans;
        this.cropRepository = cropRepository;
        this.cropNames = cropNames;
    }

    public AssistantStatusDTO getStatus() {
        return new AssistantStatusDTO(topicFinder.prepare());
    }

    public AnswerDTO answer(UUID userId, QuestionDTO dto) {
        Farmer farmer = farmerAccess.requireFarmer(userId);
        int thisYear = FinancialYear.of(LocalDate.now()).startYear();
        if (dto.topic() != null) {
            return answer(userId, farmer, dto.topic(), thisYear, "");
        }
        String question = dto.question().trim();
        Topic topic = findTopic(userId, question);
        // Neither shows a single crop, so a question that names one means its figures
        if ((topic == Topic.COMPARE || topic == Topic.SUMMARY) && namesACrop(userId, question)) {
            topic = Topic.CROPS;
        }
        return answer(userId, farmer, topic, reader.year(question, thisYear), question);
    }

    private Topic findTopic(UUID userId, String question) {
        if (!asking.add(userId)) throw busy();
        try {
            if (!places.tryAcquire()) throw busy();
            try {
                return topicFinder.find(question);
            } finally {
                places.release();
            }
        } finally {
            asking.remove(userId);
        }
    }

    private BusinessRuleException busy() {
        return new BusinessRuleException("The assistant is busy. Please try again in a moment");
    }

    private AnswerDTO answer(UUID userId, Farmer farmer, Topic topic, Integer year, String question) {
        return switch (topic) {
            case SUMMARY -> summary(userId, farmer, year);
            case PROFIT, SPENDING, EARNINGS, CROPS -> money(userId, farmer, topic, year, question);
            case UNPAID -> unpaid(userId);
            case LOANS_TAKEN, LOANS_GIVEN -> loans(userId, farmer, topic);
            case SOWN -> sown(userId, farmer, year, question);
            case COMPARE -> compare(userId);
            case OTHER -> answerOf(topic).rows(List.of()).build();
        };
    }

    private AnswerDTO.AnswerDTOBuilder answerOf(Topic topic) {
        return AnswerDTO.builder().topic(topic);
    }

    // Crops ------------------------------------------------------------------------------------------

    private AnswerDTO summary(UUID userId, Farmer farmer, Integer year) {
        return withLoans(totals(userId, Topic.SUMMARY, year),
                openLoans(userId, farmer, false), openLoans(userId, farmer, true))
                .unpaid(sum(openExpenses(userId), InvestmentDTO::getRemainingAmount))
                .rows(cropRows(reports.getAllCropProfits(userId, year)))
                .build();
    }

    /** The totals also have what was spent without a crop, so they can be more than the crops together. */
    private AnswerDTO.AnswerDTOBuilder totals(UUID userId, Topic topic, Integer year) {
        int last = year != null ? year : FinancialYear.of(LocalDate.now()).startYear();
        List<FinancialYearReportDTO> years = reports.getYearlyOverview(userId, year != null ? year : last - OLDEST, last);
        BigDecimal spent = add(years, FinancialYearReportDTO::getTotalInvestment);
        BigDecimal earned = add(years, FinancialYearReportDTO::getTotalReturns);
        return answerOf(topic).year(year).spent(spent).earned(earned).profit(earned.subtract(spent));
    }

    private AnswerDTO money(UUID userId, Farmer farmer, Topic topic, Integer year, String question) {
        List<CropProfitDTO> crops = reports.getAllCropProfits(userId, year);
        Set<UUID> asked = askedCrops(question, crops.stream().map(CropProfitDTO::getCropId).toList());
        if (asked.isEmpty()) {
            CropMetaData missing = otherCrop(question);
            return missing != null ? missing(topic, year, farmer, missing)
                    : totals(userId, topic, year).rows(cropRows(crops)).build();
        }
        List<CropProfitDTO> chosen = crops.stream().filter(c -> asked.contains(c.getCropId())).toList();
        return answerOf(topic).year(year).onlyTheseCrops(true)
                .spent(add(chosen, CropProfitDTO::getTotalInvestment))
                .earned(add(chosen, CropProfitDTO::getTotalReturns))
                .profit(add(chosen, CropProfitDTO::getProfit))
                .rows(cropRows(chosen)).build();
    }

    private Set<UUID> askedCrops(String question, List<UUID> cropIds) {
        if (question.isEmpty()) return Set.of();
        return cropRepository.findAllById(cropIds).stream().filter(crop -> reader.names(question, crop))
                .map(CropMetaData::getId).collect(Collectors.toSet());
    }

    private boolean namesACrop(UUID userId, String question) {
        List<UUID> own = reports.getAllCropProfits(userId, null).stream().map(CropProfitDTO::getCropId).toList();
        return !askedCrops(question, own).isEmpty() || otherCrop(question) != null;
    }

    private CropMetaData otherCrop(String question) {
        return question.isEmpty() ? null : reader.cropIn(question, cropRepository.findAll());
    }

    private AnswerDTO missing(Topic topic, Integer year, Farmer farmer, CropMetaData crop) {
        return answerOf(topic).year(year).missingCrop(crop.getCropName())
                .missingCropDisplayName(cropNames.displayName(crop, farmer.getState())).rows(List.of()).build();
    }

    private List<AnswerRowDTO> cropRows(List<CropProfitDTO> crops) {
        return crops.stream().map(c -> AnswerRowDTO.builder().cropName(c.getCropName())
                .cropDisplayName(c.getCropDisplayName()).spent(c.getTotalInvestment()).earned(c.getTotalReturns())
                .profit(c.getProfit()).build()).toList();
    }

    private AnswerDTO sown(UUID userId, Farmer farmer, Integer askedYear, String question) {
        int year = askedYear != null ? askedYear : FinancialYear.of(LocalDate.now()).startYear();
        var sown = cycles.getCropCyclesByYear(userId, year, null);
        Set<UUID> asked = askedCrops(question, sown.stream().map(c -> c.getCropId()).distinct().toList());
        CropMetaData missing = asked.isEmpty() ? otherCrop(question) : null;
        if (missing != null) return missing(Topic.SOWN, year, farmer, missing);
        return answerOf(Topic.SOWN).year(year).onlyTheseCrops(asked.isEmpty() ? null : true).rows(sown.stream()
                .filter(c -> asked.isEmpty() || asked.contains(c.getCropId()))
                .map(c -> AnswerRowDTO.builder().cropName(c.getCropName()).cropDisplayName(c.getCropDisplayName())
                        .area(c.getArea()).season(c.getSeason()).date(c.getSowingDate()).build()).toList()).build();
    }

    private AnswerDTO compare(UUID userId) {
        int year = FinancialYear.of(LocalDate.now()).startYear();
        return answerOf(Topic.COMPARE).rows(reports.getYearlyOverview(userId, year - 2, year).stream()
                .map(y -> AnswerRowDTO.builder().year(y.getYear()).spent(y.getTotalInvestment())
                        .earned(y.getTotalReturns()).profit(y.getProfitOrLoss()).build()).toList()).build();
    }

    // Not paid ---------------------------------------------------------------------------------------

    private List<InvestmentDTO> openExpenses(UUID userId) {
        return investments.getMyInvestments(userId).stream()
                .filter(i -> i.getRemainingAmount() != null && i.getRemainingAmount() > 0)
                .sorted(Comparator.comparing(InvestmentDTO::getRemainingAmount).reversed()).toList();
    }

    private AnswerDTO unpaid(UUID userId) {
        List<InvestmentDTO> open = openExpenses(userId);
        return answerOf(Topic.UNPAID).unpaid(sum(open, InvestmentDTO::getRemainingAmount))
                .rows(open.stream().limit(MAX_ROWS).map(i -> AnswerRowDTO.builder()
                        .cropName(i.getCropName()).cropDisplayName(i.getCropDisplayName()).name(i.getDescription())
                        .workers(workers.getWorkersByInvestment(userId, i.getInvestmentId()).stream()
                                .filter(w -> !w.isPaymentDone()).map(WorkerDTO::getName).toList())
                        .date(i.getDate() == null ? null : LocalDate.parse(i.getDate()))
                        .amount(money(i.getRemainingAmount())).build()).toList())
                .build();
    }

    // Loans ------------------------------------------------------------------------------------------

    private List<LoanTransactionDTO> openLoans(UUID userId, Farmer farmer, boolean given) {
        return loans.getLoansByFarmerAndType(userId, farmer.getId(), given).stream()
                .filter(l -> !Boolean.TRUE.equals(l.getIsClosed()))
                .sorted(Comparator.comparing((LoanTransactionDTO l) -> money(l.getRemainingPrincipal())).reversed())
                .toList();
    }

    /** Always has both sums, because the AI can mix up taken and given. The rows are of the kind asked for. */
    private AnswerDTO loans(UUID userId, Farmer farmer, Topic topic) {
        List<LoanTransactionDTO> taken = openLoans(userId, farmer, false);
        List<LoanTransactionDTO> given = openLoans(userId, farmer, true);
        return withLoans(answerOf(topic), taken, given)
                .rows(loanRows(topic == Topic.LOANS_TAKEN ? taken : given)).build();
    }

    private AnswerDTO.AnswerDTOBuilder withLoans(AnswerDTO.AnswerDTOBuilder answer, List<LoanTransactionDTO> taken,
                                                 List<LoanTransactionDTO> given) {
        return answer.owed(principal(taken)).owedInterest(interest(taken))
                .lent(principal(given)).lentInterest(interest(given));
    }

    private BigDecimal principal(List<LoanTransactionDTO> open) {
        return sum(open, LoanTransactionDTO::getRemainingPrincipal);
    }

    private BigDecimal interest(List<LoanTransactionDTO> open) {
        return sum(open, LoanTransactionDTO::getCurrentInterest);
    }

    private List<AnswerRowDTO> loanRows(List<LoanTransactionDTO> open) {
        return open.stream().limit(MAX_ROWS).map(l -> AnswerRowDTO.builder().name(l.getSource())
                .date(l.getStartDate()).amount(money(l.getRemainingPrincipal()))
                .interest(money(l.getCurrentInterest())).build()).toList();
    }

    // Amounts ----------------------------------------------------------------------------------------

    private <T> BigDecimal add(List<T> list, Function<T, BigDecimal> value) {
        return list.stream().map(value).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }

    private <T> BigDecimal sum(List<T> list, Function<T, Double> value) {
        return add(list, item -> money(value.apply(item)));
    }

    private BigDecimal money(Double value) {
        return BigDecimal.valueOf(value != null ? value : 0).setScale(2, RoundingMode.HALF_UP);
    }
}
