package com.farmabook.farmAbook.tractor.service;

import java.util.LinkedHashMap;
import com.farmabook.farmAbook.common.util.FinancialYear;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.tractor.dto.MonthlyStatsDTO;
import com.farmabook.farmAbook.tractor.dto.MonthlyStatsResponse;
import com.farmabook.farmAbook.tractor.dto.TractorDTO;
import com.farmabook.farmAbook.tractor.dto.TractorResponseDTO;
import com.farmabook.farmAbook.tractor.dto.TractorSummaryDTO;
import com.farmabook.farmAbook.tractor.dto.YearlyStatsDTO;
import com.farmabook.farmAbook.tractor.dto.YearlyStatsResponse;
import com.farmabook.farmAbook.tractor.entity.Tractor;
import com.farmabook.farmAbook.tractor.entity.TractorActivity;
import com.farmabook.farmAbook.tractor.entity.TractorExpense;
import com.farmabook.farmAbook.tractor.repository.TractorActivityRepository;
import com.farmabook.farmAbook.tractor.repository.TractorExpenseRepository;
import com.farmabook.farmAbook.tractor.repository.TractorRepository;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;
import java.util.Optional;
import java.util.ArrayList;
import java.util.Map;
import java.util.HashMap;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
public class TractorService {

    private final TractorRepository tractorRepository;
    private final TractorExpenseRepository expenseRepo;
    private final TractorActivityRepository activityRepo;

    private final FarmerAccessService farmerAccessService;

    public TractorService(TractorRepository tractorRepository , TractorExpenseRepository expenseRepo,
                          TractorActivityRepository activityRepo,
                          FarmerAccessService farmerAccessService) {
        this.tractorRepository = tractorRepository;
        this.expenseRepo = expenseRepo;
        this.activityRepo = activityRepo;
        this.farmerAccessService = farmerAccessService;
    }

    // Save tractor and return as response DTO
    public TractorResponseDTO saveTractor(UUID userId, TractorDTO dto) {
        Farmer farmer = farmerAccessService.requireOwnFarmer(userId, dto.getFarmerId());

        Tractor tractor = new Tractor();
        tractor.setSerialNumber(dto.getSerialNumber());
        tractor.setModel(dto.getModel());
        tractor.setMake(dto.getMake());
        tractor.setCapacityHp(dto.getCapacityHp());
        tractor.setStatus(dto.getStatus());
        tractor.setFarmer(farmer);

        // 🆕 Set new fields
        tractor.setPurchaseDate(dto.getPurchaseDate());
        tractor.setPurchaseCost(dto.getPurchaseCost());

        Tractor saved = tractorRepository.save(tractor);
        return toDTO(saved);
    }

    public List<TractorSummaryDTO> getTractorSummariesByFarmer(UUID userId, Long farmerId) {
        farmerAccessService.requireOwnFarmer(userId, farmerId);
        List<Tractor> tractors = tractorRepository.findByFarmerId(farmerId);
        List<TractorSummaryDTO> summaries = new ArrayList<>();

        for (Tractor tractor : tractors) {
            double totalExpenses = tractor.getExpenses().stream()
                    .mapToDouble(e -> e.getCost() != null ? e.getCost() : 0.0)
                    .sum();

            double totalFuelCost = tractor.getExpenses().stream()
                    .filter(e -> e.getType() != null && e.getType().equalsIgnoreCase("FUEL"))
                    .mapToDouble(e -> e.getCost() != null ? e.getCost() : 0.0)
                    .sum();

            double totalFuelLitres = tractor.getExpenses().stream()
                    .filter(e -> e.getType() != null && e.getType().equalsIgnoreCase("FUEL"))
                    .mapToDouble(e -> e.getLitres() != null ? e.getLitres() : 0.0)
                    .sum();

            double totalReturns = tractor.getActivities().stream()
                    .mapToDouble(a -> a.getAmountEarned() != null ? a.getAmountEarned() : 0.0)
                    .sum();

            double totalAreaWorked = tractor.getActivities().stream()
                    .mapToDouble(a -> a.getAcresWorked() != null ? a.getAcresWorked() : 0.0)
                    .sum();

            int totalTrips = tractor.getActivities().size();

            TractorSummaryDTO dto = new TractorSummaryDTO();
            dto.setTractorId(tractor.getId());
            dto.setSerialNumber(tractor.getSerialNumber());
            dto.setModel(tractor.getModel());
            dto.setMake(tractor.getMake());
            dto.setCapacityHp(tractor.getCapacityHp());
            dto.setStatus(tractor.getStatus());
            dto.setTotalExpenses(totalExpenses);
            dto.setTotalFuelCost(totalFuelCost);
            dto.setTotalFuelLitres(totalFuelLitres);
            dto.setTotalReturns(totalReturns);
            dto.setNetProfit(totalReturns - totalExpenses);
            dto.setTotalAreaWorked(totalAreaWorked);
            dto.setTotalTrips(totalTrips);

            summaries.add(dto);
        }

        return summaries;
    }

    // Get all tractors by farmer and convert to response DTOs
    public List<TractorResponseDTO> getAllTractorsByFarmer(UUID userId, Long farmerId) {
        farmerAccessService.requireOwnFarmer(userId, farmerId);
        List<Tractor> tractors = tractorRepository.findByFarmerId(farmerId);
        return tractors.stream().map(this::toDTO).collect(Collectors.toList());
    }

    public Optional<TractorResponseDTO> getTractorById(UUID userId, Long id) {
        Optional<Tractor> tractor = tractorRepository.findById(id);
        tractor.ifPresent(t -> farmerAccessService.requireOwnFarmer(userId, t.getFarmer().getId()));
        return tractor.map(this::toDTO);
    }

    public void deleteTractor(UUID userId, Long id) {
        tractorRepository.findById(id).ifPresent(tractor -> {
            farmerAccessService.requireOwnFarmer(userId, tractor.getFarmer().getId());
            tractorRepository.deleteById(id);
        });
    }

    public YearlyStatsResponse getYearlyStats(UUID userId, Long farmerId, int startYear, int endYear) {
        farmerAccessService.requireOwnFarmer(userId, farmerId);
        List<YearlyStatsDTO> yearlyData = new ArrayList<>();

        for (int year = startYear; year <= endYear; year++) {
            FinancialYear fy = new FinancialYear(year);
            List<TractorExpense> expenses =
                    expenseRepo.findByFarmerIdAndExpenseDateBetween(farmerId, fy.start(), fy.end());
            List<TractorActivity> activities =
                    activityRepo.findByFarmerIdAndActivityDateBetween(farmerId, fy.start(), fy.end());
            double totalExpenses = expenses.stream()
                    .mapToDouble(e -> orZero(e.getCost()))
                    .sum();
            double fuelLitres = expenses.stream()
                    .filter(e -> "FUEL".equalsIgnoreCase(e.getType()))
                    .mapToDouble(e -> orZero(e.getLitres()))
                    .sum();
            double totalReturns = activities.stream()
                    .mapToDouble(a -> orZero(a.getAmountEarned()))
                    .sum();
            double acresWorked = activities.stream()
                    .mapToDouble(a -> orZero(a.getAcresWorked()))
                    .sum();

            YearlyStatsDTO dto = new YearlyStatsDTO();
            dto.setYear(year);
            dto.setTotalExpenses(totalExpenses);
            dto.setTotalReturns(totalReturns);
            dto.setFuelLitres(fuelLitres);
            dto.setAcresWorked(acresWorked);
            yearlyData.add(dto);
        }
        YearlyStatsResponse response = new YearlyStatsResponse();
        response.setFarmerId(farmerId);
        response.setStartYear(startYear);
        response.setEndYear(endYear);
        response.setYearlyData(yearlyData);
        return response;
    }

    public MonthlyStatsResponse getMonthlyStats(UUID userId, Long farmerId, Integer year, Long tractorId) {
        farmerAccessService.requireOwnFarmer(userId, farmerId);
        FinancialYear fy = new FinancialYear(year);
        List<TractorActivity> activities = tractorId == null
                ? activityRepo.findByFarmerIdAndActivityDateBetween(farmerId, fy.start(), fy.end())
                : activityRepo.findByFarmerIdAndTractorIdAndActivityDateBetween(
                        farmerId, tractorId, fy.start(), fy.end());

        List<TractorExpense> expenses = tractorId == null
                ? expenseRepo.findByFarmerIdAndExpenseDateBetween(farmerId, fy.start(), fy.end())
                : expenseRepo.findByFarmerIdAndTractorIdAndExpenseDateBetween(
                        farmerId, tractorId, fy.start(), fy.end());
        Map<Integer, MonthlyStatsDTO> map = new LinkedHashMap<>(); // April first

        for (int i : FinancialYear.MONTHS) {
            MonthlyStatsDTO dto = new MonthlyStatsDTO();
            dto.setMonth(Month.of(i).getDisplayName(TextStyle.SHORT, Locale.ENGLISH));
            map.put(i, dto);
        }
        for (TractorActivity a : activities) {
            int m = a.getActivityDate().getMonthValue();
            MonthlyStatsDTO dto = map.get(m);

            dto.setReturnsAmount(dto.getReturnsAmount() + orZero(a.getAmountEarned()));
            dto.setAcresWorked(dto.getAcresWorked() + orZero(a.getAcresWorked()));
        }
        for (TractorExpense e : expenses) {
            int m = e.getExpenseDate().getMonthValue();
            MonthlyStatsDTO dto = map.get(m);

            dto.setExpenseAmount(dto.getExpenseAmount() + orZero(e.getCost()));

            if (e.getLitres() != null) {
                dto.setFuelLitres(dto.getFuelLitres() + e.getLitres());
            }
        }
        MonthlyStatsResponse response = new MonthlyStatsResponse();
        response.setFarmerId(farmerId);
        response.setTractorId(tractorId);
        response.setYear(year);
        response.setMonthlyData(new ArrayList<>(map.values()));
        return response;
    }

    private double orZero(Double value) {
        return value != null ? value : 0.0;
    }

    private TractorResponseDTO toDTO(Tractor tractor) {
        TractorResponseDTO dto = new TractorResponseDTO();
        dto.setId(tractor.getId());
        dto.setSerialNumber(tractor.getSerialNumber());
        dto.setModel(tractor.getModel());
        dto.setMake(tractor.getMake());
        dto.setCapacityHp(tractor.getCapacityHp());
        dto.setStatus(tractor.getStatus());
        dto.setFarmerId(tractor.getFarmer().getId()); // only ID
        return dto;
    }
}
