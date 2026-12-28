package com.farmabook.farmAbook.tractor.service;

import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.common.util.FinancialYear;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.tractor.dto.DieselPriceDTO;
import com.farmabook.farmAbook.tractor.dto.FuelCheckDTO;
import com.farmabook.farmAbook.tractor.dto.FuelPurchaseDTO;
import com.farmabook.farmAbook.tractor.dto.FuelReportDTO;
import com.farmabook.farmAbook.tractor.entity.Tractor;
import com.farmabook.farmAbook.tractor.entity.TractorActivity;
import com.farmabook.farmAbook.tractor.entity.TractorExpense;
import com.farmabook.farmAbook.tractor.entity.TractorFuelCheck;
import com.farmabook.farmAbook.tractor.enums.EquipmentType;
import com.farmabook.farmAbook.tractor.enums.FuelCheckKind;
import com.farmabook.farmAbook.tractor.enums.FuelUnit;
import com.farmabook.farmAbook.tractor.repository.TractorActivityRepository;
import com.farmabook.farmAbook.tractor.repository.TractorExpenseRepository;
import com.farmabook.farmAbook.tractor.repository.TractorFuelCheckRepository;
import com.farmabook.farmAbook.tractor.repository.TractorRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalDouble;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.ToDoubleFunction;

/** Diesel: its price, how much the work needs, and what was bought. */
@Service
public class TractorFuelService {

    private static final BigDecimal USUAL_PRICE = new BigDecimal("92.50");
    private static final int RECENT_DAYS = 60;
    private static final double CLEARLY_MORE = 1.25;

    private final DieselPriceStore prices;
    private final TractorRepository tractorRepository;
    private final TractorActivityRepository activityRepository;
    private final TractorExpenseRepository expenseRepository;
    private final TractorFuelCheckRepository checkRepository;
    private final FarmerAccessService farmerAccessService;

    public TractorFuelService(DieselPriceStore prices, TractorRepository tractorRepository,
                              TractorActivityRepository activityRepository, TractorExpenseRepository expenseRepository,
                              TractorFuelCheckRepository checkRepository, FarmerAccessService farmerAccessService) {
        this.prices = prices;
        this.tractorRepository = tractorRepository;
        this.activityRepository = activityRepository;
        this.expenseRepository = expenseRepository;
        this.checkRepository = checkRepository;
        this.farmerAccessService = farmerAccessService;
    }

    /** @param tractorId null for all tractors */
    @Transactional(readOnly = true)
    public FuelReportDTO getReport(UUID userId, Long tractorId, Integer year) {
        Long farmerId = farmerAccessService.requireFarmer(userId).getId();
        List<Tractor> tractors = tractorId == null ? tractorRepository.findByFarmerId(farmerId)
                : List.of(requireOwnTractor(userId, tractorId));
        List<TractorFuelCheck> checks = tractors.stream()
                .flatMap(t -> checkRepository.findByTractor_IdOrderByCreatedAtDesc(t.getId()).stream()).toList();
        LocalDate today = LocalDate.now();
        FinancialYear fy = year == null ? FinancialYear.of(today) : new FinancialYear(year);
        LocalDate yearAgo = today.minusYears(1);
        LocalDate from = fy.start().isBefore(yearAgo) ? fy.start() : yearAgo;
        LocalDate to = fy.end().isAfter(today) ? fy.end() : today;
        List<TractorExpense> bought = purchases(farmerId, tractorId, from, to);
        List<TractorActivity> work = work(farmerId, tractorId, from, to);

        DieselPriceDTO price = priceFor(farmerId);
        OptionalDouble factor = FuelMath.factor(bought, work, checks, yearAgo, today);
        LocalDate recent = today.minusDays(RECENT_DAYS);
        OptionalDouble now = FuelMath.factor(bought, work, checks, recent, today);
        OptionalDouble before = FuelMath.factor(bought, work, checks, yearAgo, recent.minusDays(1));
        Integer more = now.isPresent() && before.isPresent() && now.getAsDouble() > before.getAsDouble() * CLEARLY_MORE
                ? (int) Math.round((now.getAsDouble() / before.getAsDouble() - 1) * 100) : null;

        List<TractorExpense> boughtInYear = bought.stream().filter(e -> isIn(fy, e.getExpenseDate())).toList();
        List<TractorActivity> workInYear = work.stream().filter(a -> isIn(fy, a.getActivityDate())).toList();
        double litres = sum(boughtInYear, TractorExpense::getLitres);
        double cost = sum(boughtInYear, e -> orZero(e.getCost()));
        return new FuelReportDTO(price, rounded(litres), rounded(cost), litres == 0 ? null : rounded(cost / litres),
                factor.isPresent(), more, rates(factor.orElse(1)), months(boughtInYear, workInYear),
                odd(boughtInYear, price),
                tractors.stream().filter(t -> tractorId != null || "active".equalsIgnoreCase(t.getStatus()))
                        .map(t -> toDTO(tankOf(t))).toList(),
                checks.stream().filter(c -> isIn(fy, FuelMath.dayOf(c)))
                        .sorted(Comparator.comparing(TractorFuelCheck::getCreatedAt).reversed())
                        .map(c -> new FuelReportDTO.Check(c.getId(), nameOf(c.getTractor()), c.getKind(), c.getLitres(),
                                c.getLitresLeft(), c.getDifference(), FuelMath.dayOf(c)))
                        .toList());
    }

    /** Diesel for a planned job. Null for work by the hour, whose length is not known yet. */
    public BigDecimal expectedLitres(Long farmerId, Long tractorId, EquipmentType type, BigDecimal acres) {
        if (type != null && type.getFuelUnit() == FuelUnit.HOUR) return null;
        LocalDate today = LocalDate.now();
        LocalDate yearAgo = today.minusYears(1);
        double factor = FuelMath.factor(purchases(farmerId, tractorId, yearAgo, today),
                work(farmerId, tractorId, yearAgo, today),
                tractorId == null ? List.of() : checkRepository.findByTractor_IdOrderByCreatedAtDesc(tractorId),
                yearAgo, today).orElse(1);
        return rounded(acres.doubleValue() * litresFor(type) * factor);
    }

    /** Price in the area of the farmer, else what they last paid, else a usual price. */
    public DieselPriceDTO priceFor(Long farmerId) {
        return prices.find(farmerId).orElseGet(() -> {
            LocalDate today = LocalDate.now();
            return purchases(farmerId, null, today.minusDays(90), today).stream()
                    .filter(e -> isPossible(orZero(e.getCost()) / e.getLitres()))
                    .max(Comparator.comparing(TractorExpense::getExpenseDate).thenComparing(TractorExpense::getId))
                    .map(e -> new DieselPriceDTO(rounded(e.getCost() / e.getLitres()), DieselPriceDTO.Source.OWN, null, null))
                    .orElse(new DieselPriceDTO(USUAL_PRICE, DieselPriceDTO.Source.USUAL, null, null));
        });
    }

    /** Sets the diesel a job used, or clears it with null. It keeps the price it was first noted with. */
    public void note(TractorActivity activity, BigDecimal litres) {
        if (litres == null) {
            activity.setFuelLitres(null);
            activity.setFuelCost(null);
            return;
        }
        if (activity.getTractor() == null) throw new BusinessRuleException("Diesel can only be noted for work of a tractor");
        litres = litres.setScale(2, RoundingMode.HALF_UP);
        BigDecimal cost = activity.getFuelLitres() != null && activity.getFuelCost() != null
                ? activity.getFuelCost().multiply(litres).divide(activity.getFuelLitres(), 2, RoundingMode.HALF_UP)
                : priceFor(activity.getFarmer().getId()).perLitre().multiply(litres).setScale(2, RoundingMode.HALF_UP);
        activity.setFuelLitres(litres);
        activity.setFuelCost(cost);
    }

    /** Corrects mistyped litres or money of a diesel purchase. */
    @Transactional
    public void correctPurchase(UUID userId, Long expenseId, FuelPurchaseDTO dto) {
        TractorExpense expense = expenseRepository.findById(expenseId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense not found with id " + expenseId));
        farmerAccessService.requireOwnFarmer(userId, expense.getFarmer().getId());
        if (!"fuel".equalsIgnoreCase(expense.getType())) throw new BusinessRuleException("This expense is not for diesel");
        expense.setLitres(dto.litres().doubleValue());
        expense.setCost(dto.cost().doubleValue());
        expenseRepository.save(expense);
    }

    /** Corrects the estimated diesel in the tank of a tractor. */
    @Transactional
    public void addCheck(UUID userId, FuelCheckDTO dto) {
        Tank tank = tankOf(requireOwnTractor(userId, dto.tractorId()));
        BigDecimal litres = dto.litres().setScale(2, RoundingMode.HALF_UP);
        BigDecimal estimate = tank.left().isPresent() ? rounded(tank.left().getAsDouble()) : null;
        BigDecimal left = litres;
        if (dto.kind() != FuelCheckKind.LEFT) {
            if (litres.signum() == 0) throw new BusinessRuleException("Enter the litres that were used or lost");
            left = estimate == null ? BigDecimal.ZERO : estimate.subtract(litres).max(BigDecimal.ZERO);
        }
        TractorFuelCheck check = new TractorFuelCheck();
        check.setTractor(tank.tractor());
        check.setKind(dto.kind());
        check.setLitres(litres);
        check.setLitresLeft(left);
        check.setDifference(dto.kind() != FuelCheckKind.LEFT ? litres.negate()
                : estimate == null ? null : litres.subtract(estimate));
        check.setLastExpenseId(tank.bought().stream().mapToLong(TractorExpense::getId).max().orElse(0));
        check.setLastActivityId(tank.work().stream().mapToLong(TractorActivity::getId).max().orElse(0));
        check.setCreatedAt(LocalDateTime.now());
        checkRepository.save(check);
    }

    /** Takes back a mistaken check. The estimate goes on from the one before. */
    @Transactional
    public void removeCheck(UUID userId, UUID checkId) {
        TractorFuelCheck check = checkRepository.findById(checkId)
                .orElseThrow(() -> new ResourceNotFoundException("Fuel check not found with id " + checkId));
        farmerAccessService.requireOwnFarmer(userId, check.getTractor().getFarmer().getId());
        checkRepository.delete(check);
    }

    private record Tank(Tractor tractor, List<TractorExpense> bought, List<TractorActivity> work,
                        TractorFuelCheck lastCheck, OptionalDouble left) {
    }

    private Tank tankOf(Tractor tractor) {
        List<TractorExpense> bought = expenseRepository.findByTractorId(tractor.getId());
        List<TractorActivity> work = activityRepository.findByTractorId(tractor.getId());
        List<TractorFuelCheck> checks = checkRepository.findByTractor_IdOrderByCreatedAtDesc(tractor.getId());
        TractorFuelCheck last = checks.isEmpty() ? null : checks.get(0);
        LocalDate today = LocalDate.now();
        double factor = FuelMath.factor(bought, work, checks, today.minusYears(1), today).orElse(1);
        return new Tank(tractor, bought, work, last, FuelMath.left(bought, work, last, factor));
    }

    private static FuelReportDTO.Tank toDTO(Tank tank) {
        return new FuelReportDTO.Tank(tank.tractor().getId(), nameOf(tank.tractor()),
                tank.left().isPresent() ? rounded(tank.left().getAsDouble()) : null,
                tank.lastCheck() == null ? null : FuelMath.dayOf(tank.lastCheck()));
    }

    private static String nameOf(Tractor tractor) {
        return tractor.getModel() == null || tractor.getModel().isBlank() ? tractor.getSerialNumber() : tractor.getModel();
    }

    private Tractor requireOwnTractor(UUID userId, Long tractorId) {
        Tractor tractor = tractorRepository.findById(tractorId)
                .orElseThrow(() -> new ResourceNotFoundException("Tractor not found with id " + tractorId));
        farmerAccessService.requireOwnFarmer(userId, tractor.getFarmer().getId());
        return tractor;
    }

    private List<TractorExpense> purchases(Long farmerId, Long tractorId, LocalDate from, LocalDate to) {
        List<TractorExpense> all = tractorId == null
                ? expenseRepository.findByFarmerIdAndExpenseDateBetween(farmerId, from, to)
                : expenseRepository.findByFarmerIdAndTractorIdAndExpenseDateBetween(farmerId, tractorId, from, to);
        // Diesel for equipment alone, for example a pump, has no work of a tractor to compare with
        return all.stream().filter(e -> e.getTractor() != null && FuelMath.isFuel(e)).toList();
    }

    private List<TractorActivity> work(Long farmerId, Long tractorId, LocalDate from, LocalDate to) {
        List<TractorActivity> all = tractorId == null
                ? activityRepository.findByFarmerIdAndActivityDateBetween(farmerId, from, to)
                : activityRepository.findByFarmerIdAndTractorIdAndActivityDateBetween(farmerId, tractorId, from, to);
        return all.stream().filter(a -> a.getTractor() != null).toList();
    }

    private static List<FuelReportDTO.Rate> rates(double factor) {
        List<FuelReportDTO.Rate> rates = new ArrayList<>();
        rates.add(new FuelReportDTO.Rate(null, rounded(FuelMath.LITRES_PER_ACRE * factor), FuelUnit.ACRE));
        for (EquipmentType type : EquipmentType.values()) {
            rates.add(new FuelReportDTO.Rate(type, rounded(litresFor(type) * factor), type.getFuelUnit()));
        }
        return rates;
    }

    private static double litresFor(EquipmentType type) {
        return type == null ? FuelMath.LITRES_PER_ACRE : type.getFuelLitres().doubleValue();
    }

    private static List<FuelReportDTO.MonthTotal> months(List<TractorExpense> bought, List<TractorActivity> work) {
        TreeSet<LocalDate> months = new TreeSet<>(Comparator.reverseOrder());
        bought.forEach(e -> months.add(e.getExpenseDate().withDayOfMonth(1)));
        work.forEach(a -> months.add(a.getActivityDate().withDayOfMonth(1)));
        return months.stream().map(month -> {
            var purchases = bought.stream().filter(e -> e.getExpenseDate().withDayOfMonth(1).equals(month)).toList();
            var jobs = work.stream().filter(a -> a.getActivityDate().withDayOfMonth(1).equals(month)).toList();
            return new FuelReportDTO.MonthTotal(month, rounded(sum(purchases, TractorExpense::getLitres)),
                    rounded(sum(purchases, e -> orZero(e.getCost()))), rounded(sum(jobs, a -> orZero(a.getAcresWorked()))),
                    rounded(sum(jobs, FuelMath::hours)));
        }).toList();
    }

    private static List<FuelReportDTO.Purchase> odd(List<TractorExpense> bought, DieselPriceDTO price) {
        return bought.stream()
                .filter(e -> {
                    double paid = orZero(e.getCost()) / e.getLitres();
                    double usual = price.perLitre().doubleValue();
                    return price.source() == DieselPriceDTO.Source.AREA
                            ? paid < usual * 0.75 || paid > usual * 1.25 : !isPossible(paid);
                })
                .sorted(Comparator.comparing(TractorExpense::getExpenseDate).reversed())
                .map(e -> new FuelReportDTO.Purchase(e.getId(), e.getExpenseDate(), rounded(e.getLitres()),
                        rounded(orZero(e.getCost())), rounded(orZero(e.getCost()) / e.getLitres())))
                .toList();
    }

    private static boolean isPossible(double perLitre) {
        return perLitre >= 70 && perLitre <= 130;
    }

    private static boolean isIn(FinancialYear year, LocalDate date) {
        return !date.isBefore(year.start()) && !date.isAfter(year.end());
    }

    private static <T> double sum(List<T> rows, ToDoubleFunction<T> value) {
        return rows.stream().mapToDouble(value).sum();
    }

    private static double orZero(Double value) {
        return value == null ? 0 : value;
    }

    // Returns and expenses are stored as doubles
    private static BigDecimal rounded(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }
}
