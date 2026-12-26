package com.farmabook.farmAbook.cultivation.service;

import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;
import com.farmabook.farmAbook.catalog.crop.repository.CropMetaDataRepository;
import com.farmabook.farmAbook.catalog.crop.service.CropNameService;
import com.farmabook.farmAbook.catalog.location.entity.State;
import com.farmabook.farmAbook.common.util.FinancialYear;
import com.farmabook.farmAbook.cultivation.dto.CropProfitDTO;
import com.farmabook.farmAbook.cultivation.dto.CropProfitReportDTO;
import com.farmabook.farmAbook.cultivation.dto.FinancialYearReportDTO;
import com.farmabook.farmAbook.cultivation.repository.CropReturnRepository;
import com.farmabook.farmAbook.cultivation.repository.InvestmentRepository;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Profit reports built from crop cycles. Entries without a date are not part of any report. */
@Service
public class CultivationReportService {

    private static final int MAX_YEARS = 50;
    private static final int CROPS_PER_LIST = 5;
    private static final Comparator<CropProfitDTO> BY_PROFIT = Comparator.comparing(CropProfitDTO::getProfit)
            .thenComparing(CropProfitDTO::getCropName);

    private final InvestmentRepository investmentRepository;
    private final CropReturnRepository cropReturnRepository;
    private final CropMetaDataRepository cropMetaDataRepository;
    private final FarmerAccessService farmerAccessService;
    private final CropNameService cropNameService;

    public CultivationReportService(InvestmentRepository investmentRepository,
                                    CropReturnRepository cropReturnRepository,
                                    CropMetaDataRepository cropMetaDataRepository,
                                    FarmerAccessService farmerAccessService,
                                    CropNameService cropNameService) {
        this.investmentRepository = investmentRepository;
        this.cropReturnRepository = cropReturnRepository;
        this.cropMetaDataRepository = cropMetaDataRepository;
        this.farmerAccessService = farmerAccessService;
        this.cropNameService = cropNameService;
    }

    // One row per financial year, oldest first; years without entries are zero
    @Transactional(readOnly = true)
    public List<FinancialYearReportDTO> getYearlyOverview(UUID userId, int startYear, int endYear) {
        if (endYear < startYear || (long) endYear - startYear >= MAX_YEARS) {
            throw new IllegalArgumentException("Choose a range of 1 to " + MAX_YEARS + " years");
        }
        UUID farmerId = farmerAccessService.requireFarmer(userId).getFarmerId();
        LocalDate start = new FinancialYear(startYear).start();
        LocalDate end = new FinancialYear(endYear).end();

        Map<FinancialYear, List<InvestmentRepository.DailyTotals>> investments =
                investmentRepository.sumByDate(farmerId, start, end).stream()
                        .collect(Collectors.groupingBy(t -> FinancialYear.of(t.getOnDate())));
        Map<FinancialYear, List<CropReturnRepository.DailyTotals>> returns =
                cropReturnRepository.sumByDate(farmerId, start, end).stream()
                        .collect(Collectors.groupingBy(t -> FinancialYear.of(t.getOnDate())));

        List<FinancialYearReportDTO> report = new ArrayList<>();
        for (int year = startYear; year <= endYear; year++) {
            FinancialYear fy = new FinancialYear(year);
            var invested = investments.getOrDefault(fy, List.of());
            var returned = returns.getOrDefault(fy, List.of());
            BigDecimal totalInvestment = sum(invested, InvestmentRepository.DailyTotals::getAmount);
            BigDecimal totalReturns = sum(returned, CropReturnRepository.DailyTotals::getAmount);
            BigDecimal profit = totalReturns.subtract(totalInvestment);
            report.add(new FinancialYearReportDTO(year,
                    totalInvestment,
                    sum(invested, InvestmentRepository.DailyTotals::getRemaining),
                    totalReturns,
                    sum(returned, CropReturnRepository.DailyTotals::getQuantity),
                    profit,
                    percentage(profit, totalInvestment)));
        }
        return report;
    }

    // Best and worst crops by profit, for one financial year or for all time when year is null
    @Transactional(readOnly = true)
    public CropProfitReportDTO getCropProfits(UUID userId, Integer year) {
        List<CropProfitDTO> crops = getAllCropProfits(userId, year);
        return new CropProfitReportDTO(
                crops.stream().limit(CROPS_PER_LIST).toList(),
                crops.stream().sorted(BY_PROFIT).limit(CROPS_PER_LIST).toList());
    }

    // Every crop with entries, highest profit first
    @Transactional(readOnly = true)
    public List<CropProfitDTO> getAllCropProfits(UUID userId, Integer year) {
        Farmer farmer = farmerAccessService.requireFarmer(userId);
        LocalDate start = year != null ? new FinancialYear(year).start() : LocalDate.of(1900, 1, 1);
        LocalDate end = year != null ? new FinancialYear(year).end() : LocalDate.of(9999, 12, 31);

        Map<UUID, BigDecimal> invested = investmentRepository.sumByCrop(farmer.getFarmerId(), start, end).stream()
                .collect(Collectors.toMap(InvestmentRepository.CropTotals::getCropId,
                        InvestmentRepository.CropTotals::getAmount));
        Map<UUID, CropReturnRepository.CropTotals> returned =
                cropReturnRepository.sumByCrop(farmer.getFarmerId(), start, end).stream()
                        .collect(Collectors.toMap(CropReturnRepository.CropTotals::getCropId, Function.identity()));

        Set<UUID> cropIds = new HashSet<>(invested.keySet());
        cropIds.addAll(returned.keySet());

        return cropMetaDataRepository.findAllById(cropIds).stream()
                .map(crop -> toProfit(crop, farmer.getState(), invested.get(crop.getId()), returned.get(crop.getId())))
                .sorted(BY_PROFIT.reversed())
                .toList();
    }

    private CropProfitDTO toProfit(CropMetaData crop, State state, BigDecimal invested,
                                   CropReturnRepository.CropTotals returned) {
        BigDecimal investment = money(invested);
        BigDecimal returns = money(returned != null ? returned.getAmount() : null);
        return new CropProfitDTO(crop.getId(), crop.getCropName(), cropNameService.displayName(crop, state),
                investment, returns, money(returned != null ? returned.getQuantity() : null),
                returns.subtract(investment));
    }

    private <T> BigDecimal sum(List<T> rows, Function<T, BigDecimal> value) {
        return money(rows.stream().map(value).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    private BigDecimal money(BigDecimal value) {
        return (value != null ? value : BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal percentage(BigDecimal profit, BigDecimal investment) {
        if (investment.signum() == 0) return money(null);
        return profit.multiply(BigDecimal.valueOf(100)).divide(investment, 2, RoundingMode.HALF_UP);
    }
}
