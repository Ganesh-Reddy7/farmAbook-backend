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
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.stream.Collectors;

/**
 * Answers questions of farmers about their own records. The AI only finds the topic of the question, and only when
 * fixed rules do not; every figure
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
    private final PeriodReader periods;
    private final PeriodAnswers days;
    private final PersonAnswers people;
    private final TractorAnswers tractor;
    private final TradeAnswers trade;

    /** The AI answers one question after the other. More than this would wait too long. */
    private final Semaphore places = new Semaphore(4);
    private final Set<UUID> asking = ConcurrentHashMap.newKeySet();

    public AssistantService(TopicFinder topicFinder, QuestionReader reader, FarmerAccessService farmerAccess,
                            CultivationReportService reports, InvestmentService investments, WorkerService workers,
                            ParcelCropCycleService cycles, LoanService loans, CropMetaDataRepository cropRepository,
                            CropNameService cropNames, PeriodReader periods, PeriodAnswers days,
                            PersonAnswers people, TractorAnswers tractor, TradeAnswers trade) {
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
        this.periods = periods;
        this.days = days;
        this.people = people;
        this.tractor = tractor;
        this.trade = trade;
    }

    public AssistantStatusDTO getStatus() {
        return new AssistantStatusDTO(topicFinder.prepare());
    }

    public AnswerDTO answer(UUID userId, QuestionDTO dto) {
        Farmer farmer = farmerAccess.requireFarmer(userId);
        LocalDate today = LocalDate.now();
        int thisYear = FinancialYear.of(today).startYear();
        if (dto.topic() != null) {
            return answer(userId, farmer, dto.topic(), new Asked("", thisYear, null, Set.of()));
        }
        String question = dto.question().trim();
        AnswerDTO person = people.find(userId, farmer.getId(), question);
        if (person != null) return person;

        Integer year = reader.year(question, thisYear);
        Asked asked = new Asked(question, year,
                periods.find(question, today, year != null && year == thisYear - 1), tractor.named(userId, question));
        Topic topic = asked.equipment().isEmpty() ? null : Topic.EQUIPMENT;
        if (topic == null) topic = reader.sureTopic(question, !cropsIn(question).isEmpty());
        if (topic == null) topic = findTopic(userId, question);
        // Neither shows a single crop, so a question that names one means its figures
        if ((topic == Topic.COMPARE || topic == Topic.SUMMARY) && namesACrop(userId, question)) {
            topic = Topic.CROPS;
        }
        return answer(userId, farmer, topic, asked);
    }

    /**
     * What fixed rules found in the question.
     *
     * @param year   null for all years
     * @param period set when it is about days, weeks or months instead of a year
     */
    private record Asked(String question, Integer year, DateRange period, Set<UUID> equipment) {

        DateRange range() {
            if (period != null) return period;
            return year == null ? null : new DateRange(new FinancialYear(year).start(), new FinancialYear(year).end());
        }

        AnswerDTO.AnswerDTOBuilder answer() {
            return period == null ? AnswerDTO.builder().year(year)
                    : AnswerDTO.builder().from(period.from()).to(period.to());
        }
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

    private AnswerDTO answer(UUID userId, Farmer farmer, Topic topic, Asked asked) {
        Integer year = asked.year();
        String question = asked.question();
        return switch (topic) {
            case SUMMARY, PROFIT, SPENDING, EARNINGS, CROPS -> asked.period() != null
                    ? money(userId, farmer, topic == Topic.SUMMARY ? Topic.PROFIT : topic, asked.period(), question)
                    : topic == Topic.SUMMARY ? summary(userId, farmer, year)
                    : money(userId, farmer, topic, year, question);
            case UNPAID -> unpaid(userId);
            case LOANS_TAKEN, LOANS_GIVEN -> loans(userId, farmer, topic);
            case SOWN -> sown(userId, farmer, year, question);
            case COMPARE -> compare(userId);
            case TRACTOR -> tractor.tractor(userId, farmer.getId(), asked.answer(), asked.range());
            case EQUIPMENT -> tractor.equipment(userId, farmer.getId(), asked.answer(), asked.range(), asked.equipment());
            case MANDI_PRICE -> mandiPrice(userId, farmer, question);
            case MARKET -> trade.market(userId);
            case PERSON, OTHER -> answerOf(Topic.OTHER).rows(List.of()).build();
        };
    }

    /** Without a crop in the question: the crops sown this year. */
    private AnswerDTO mandiPrice(UUID userId, Farmer farmer, String question) {
        List<CropMetaData> named = question.isEmpty() ? List.of() : cropsIn(question);
        Set<UUID> own = !named.isEmpty() ? Set.of() : cycles
                .getCropCyclesByYear(userId, FinancialYear.of(LocalDate.now()).startYear(), null).stream()
                .map(c -> c.getCropId()).filter(Objects::nonNull).collect(Collectors.toSet());
        AnswerDTO answer = trade.prices(userId, farmer.getState(), question,
                named.stream().map(CropMetaData::getId).collect(Collectors.toSet()), own);
        return answer.rows().isEmpty() && !named.isEmpty()
                ? missing(answerOf(Topic.MANDI_PRICE), farmer, named.get(0)) : answer;
    }

    /** All crops of the list that the question names. */
    private List<CropMetaData> cropsIn(String question) {
        List<CropMetaData> all = cropRepository.findAll();
        CropMetaData exact = reader.cropIn(question, all);
        return exact == null ? all.stream().filter(crop -> reader.names(question, crop)).toList()
                : all.stream().filter(crop -> exact.getCropName().equals(crop.getCropName())).toList();
    }

    private AnswerDTO money(UUID userId, Farmer farmer, Topic topic, DateRange period, String question) {
        List<UUID> own = reports.getAllCropProfits(userId, null).stream().map(CropProfitDTO::getCropId).toList();
        Set<UUID> asked = askedCrops(question, own);
        if (asked.isEmpty()) {
            CropMetaData missing = otherCrop(question);
            if (missing != null) {
                return missing(answerOf(topic).from(period.from()).to(period.to()), farmer, missing);
            }
        }
        return days.answer(userId, topic, period, cropRepository.findAllById(asked).stream()
                .filter(crop -> asked.contains(crop.getId())).map(CropMetaData::getCropName).collect(Collectors.toSet()));
    }

    private AnswerDTO.AnswerDTOBuilder answerOf(Topic topic) {
        return AnswerDTO.builder().topic(topic);
    }

    // Crops ------------------------------------------------------------------------------------------

    private AnswerDTO summary(UUID userId, Farmer farmer, Integer year) {
        return withLoans(totals(userId, Topic.SUMMARY, year),
                openLoans(userId, farmer, false), openLoans(userId, farmer, true))
                .unpaid(Money.sum(openExpenses(userId), InvestmentDTO::getRemainingAmount))
                .rows(cropRows(reports.getAllCropProfits(userId, year)))
                .build();
    }

    /** The totals also have what was spent without a crop, so they can be more than the crops together. */
    private AnswerDTO.AnswerDTOBuilder totals(UUID userId, Topic topic, Integer year) {
        int last = year != null ? year : FinancialYear.of(LocalDate.now()).startYear();
        List<FinancialYearReportDTO> years = reports.getYearlyOverview(userId, year != null ? year : last - OLDEST, last);
        BigDecimal spent = Money.add(years, FinancialYearReportDTO::getTotalInvestment);
        BigDecimal earned = Money.add(years, FinancialYearReportDTO::getTotalReturns);
        return answerOf(topic).year(year).spent(spent).earned(earned).profit(earned.subtract(spent));
    }

    private AnswerDTO money(UUID userId, Farmer farmer, Topic topic, Integer year, String question) {
        List<CropProfitDTO> crops = reports.getAllCropProfits(userId, year);
        Set<UUID> asked = askedCrops(question, crops.stream().map(CropProfitDTO::getCropId).toList());
        if (asked.isEmpty()) {
            CropMetaData missing = otherCrop(question);
            return missing != null ? missing(answerOf(topic).year(year), farmer, missing)
                    : withCrops(totals(userId, topic, year), topic, crops, question);
        }
        List<CropProfitDTO> chosen = crops.stream().filter(c -> asked.contains(c.getCropId())).toList();
        return answerOf(topic).year(year).onlyTheseCrops(true)
                .spent(Money.add(chosen, CropProfitDTO::getTotalInvestment))
                .earned(Money.add(chosen, CropProfitDTO::getTotalReturns))
                .profit(Money.add(chosen, CropProfitDTO::getProfit))
                .rows(cropRows(chosen)).build();
    }

    private AnswerDTO withCrops(AnswerDTO.AnswerDTOBuilder answer, Topic topic, List<CropProfitDTO> crops, String question) {
        if (topic != Topic.CROPS || !reader.asksForWorst(question)) return answer.rows(cropRows(crops)).build();
        List<CropProfitDTO> lowest = crops.stream().sorted(Comparator.comparing(CropProfitDTO::getProfit)).toList();
        return answer.lowestFirst(true).rows(cropRows(lowest)).build();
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

    private AnswerDTO missing(AnswerDTO.AnswerDTOBuilder answer, Farmer farmer, CropMetaData crop) {
        return answer.missingCrop(crop.getCropName())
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
        if (missing != null) return missing(answerOf(Topic.SOWN).year(year), farmer, missing);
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
        return answerOf(Topic.UNPAID).unpaid(Money.sum(open, InvestmentDTO::getRemainingAmount))
                .rows(open.stream().limit(MAX_ROWS).map(i -> AnswerRowDTO.builder()
                        .cropName(i.getCropName()).cropDisplayName(i.getCropDisplayName()).name(i.getDescription())
                        .workers(workers.getWorkersByInvestment(userId, i.getInvestmentId()).stream()
                                .filter(w -> !w.isPaymentDone()).map(WorkerDTO::getName).toList())
                        .date(i.getDate() == null ? null : LocalDate.parse(i.getDate()))
                        .amount(Money.of(i.getRemainingAmount())).build()).toList())
                .build();
    }

    // Loans ------------------------------------------------------------------------------------------

    private List<LoanTransactionDTO> openLoans(UUID userId, Farmer farmer, boolean given) {
        return loans.getLoansByFarmerAndType(userId, farmer.getId(), given).stream()
                .filter(l -> !Boolean.TRUE.equals(l.getIsClosed()))
                .sorted(Comparator.comparing((LoanTransactionDTO l) -> Money.of(l.getRemainingPrincipal())).reversed())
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
        return Money.sum(open, LoanTransactionDTO::getRemainingPrincipal);
    }

    private BigDecimal interest(List<LoanTransactionDTO> open) {
        return Money.sum(open, LoanTransactionDTO::getCurrentInterest);
    }

    private List<AnswerRowDTO> loanRows(List<LoanTransactionDTO> open) {
        return open.stream().limit(MAX_ROWS).map(l -> AnswerRowDTO.builder().name(l.getSource())
                .date(l.getStartDate()).amount(Money.of(l.getRemainingPrincipal()))
                .interest(Money.of(l.getCurrentInterest())).build()).toList();
    }
}
