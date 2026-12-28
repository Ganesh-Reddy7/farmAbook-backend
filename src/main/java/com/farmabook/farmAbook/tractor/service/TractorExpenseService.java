package com.farmabook.farmAbook.tractor.service;

import java.util.LinkedHashMap;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.util.FinancialYear;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.tractor.dto.ExpenseTrendRangeDTO;
import com.farmabook.farmAbook.tractor.dto.MonthlyExpenseDTO;
import com.farmabook.farmAbook.tractor.dto.TractorExpenseDTO;
import com.farmabook.farmAbook.tractor.dto.TractorExpenseSummaryDTO;
import com.farmabook.farmAbook.tractor.dto.YearlyExpenseDTO;
import com.farmabook.farmAbook.tractor.entity.Tractor;
import com.farmabook.farmAbook.tractor.entity.TractorEquipment;
import com.farmabook.farmAbook.tractor.entity.TractorExpense;
import com.farmabook.farmAbook.tractor.repository.TractorExpenseRepository;
import com.farmabook.farmAbook.tractor.repository.TractorRepository;

import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;
import java.time.Month;
import java.util.Map;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.stream.Collectors;

@Service
public class TractorExpenseService {

    private final TractorExpenseRepository expenseRepository;
    private final TractorRepository tractorRepository;
    private final FarmerAccessService farmerAccessService;
    private final TractorEquipmentService equipmentService;

    public TractorExpenseService(
            TractorExpenseRepository expenseRepository,
            TractorRepository tractorRepository,
            FarmerAccessService farmerAccessService,
            TractorEquipmentService equipmentService
    ) {
        this.expenseRepository = expenseRepository;
        this.tractorRepository = tractorRepository;
        this.farmerAccessService = farmerAccessService;
        this.equipmentService = equipmentService;
    }

    private Tractor getOwnedTractor(UUID userId, Long id) {
        Tractor tractor = tractorRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Tractor not found with id " + id));
        farmerAccessService.requireOwnFarmer(userId, tractor.getFarmer().getId());
        return tractor;
    }

    // ✅ Save expense from DTO
    public TractorExpenseDTO saveExpense(UUID userId, TractorExpenseDTO dto) {
        TractorEquipment equipment = equipmentService.findUsable(userId, dto.getEquipmentId());
        if (dto.getTractorId() == null && equipment == null) {
            throw new BusinessRuleException("Choose a tractor or equipment");
        }
        Tractor tractor = dto.getTractorId() == null ? null : getOwnedTractor(userId, dto.getTractorId());

        Farmer farmer = farmerAccessService.requireOwnFarmer(userId, dto.getFarmerId());

        TractorExpense expense = new TractorExpense();
        expense.setTractor(tractor);
        expense.setEquipment(equipment);
        expense.setFarmer(farmer);
        expense.setExpenseDate(dto.getExpenseDate());
        expense.setType(dto.getType());
        expense.setLitres(dto.getLitres());
        expense.setCost(dto.getCost());
        expense.setNotes(dto.getNotes());

        TractorExpense saved = expenseRepository.save(expense);
        return mapToDTO(saved);
    }

    // ✅ Get expenses by farmer
    public List<TractorExpenseDTO> getExpensesByFarmer(UUID userId, Long farmerId) {
        farmerAccessService.requireOwnFarmer(userId, farmerId);
        return expenseRepository.findByFarmerId(farmerId)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    // ✅ Get expenses by tractor
    public List<TractorExpenseDTO> getExpensesByTractor(UUID userId, Long tractorId) {
        getOwnedTractor(userId, tractorId);
        return expenseRepository.findByTractorId(tractorId)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    public ExpenseTrendRangeDTO getExpenseTrendRange(UUID userId, Long farmerId, int startYear, int endYear) {
        farmerAccessService.requireOwnFarmer(userId, farmerId);

        List<YearlyExpenseDTO> yearlyList = new ArrayList<>();

        for (int year = startYear; year <= endYear; year++) {
            FinancialYear fy = new FinancialYear(year);

            List<TractorExpense> expenses =
                    expenseRepository.findByFarmerIdAndExpenseDateBetween(farmerId, fy.start(), fy.end());

            // Create monthly totals map initialized with zeros
            Map<Integer, Double> monthly = new LinkedHashMap<>(); // April first
            for (int m : FinancialYear.MONTHS) monthly.put(m, 0.0);

            // Fill actual expenses
            for (TractorExpense e : expenses) {
                int month = e.getExpenseDate().getMonthValue();
                monthly.put(month, monthly.get(month) + (e.getCost() != null ? e.getCost() : 0.0));
            }

            // Convert to DTO list
            List<MonthlyExpenseDTO> monthlyDTOs = monthly.entrySet()
                    .stream()
                    .map(entry -> new MonthlyExpenseDTO(
                            Month.of(entry.getKey()).name().substring(0, 3),
                            entry.getValue()
                    ))
                    .collect(Collectors.toList());

            double yearlyTotal = expenses.stream()
                    .mapToDouble(e -> e.getCost() != null ? e.getCost() : 0.0)
                    .sum();

            YearlyExpenseDTO y = new YearlyExpenseDTO();
            y.setYear(year);
            y.setMonthlyExpenses(monthlyDTOs);
            y.setTotalYearExpense(yearlyTotal);

            yearlyList.add(y);
        }

        ExpenseTrendRangeDTO result = new ExpenseTrendRangeDTO();
        result.setFarmerId(farmerId);
        result.setStartYear(startYear);
        result.setEndYear(endYear);
        result.setYearlyData(yearlyList);

        return result;
    }

    public TractorExpenseSummaryDTO getFarmerExpenseSummary(UUID userId, Long farmerId) {
        farmerAccessService.requireOwnFarmer(userId, farmerId);

        List<TractorExpense> expenses = expenseRepository.findByFarmer(farmerId);

        double fuel = 0, repair = 0, other = 0;

        for (TractorExpense e : expenses) {
            switch (e.getType().toUpperCase()) {
                case "FUEL":
                    fuel += e.getCost();
                    break;

                case "REPAIR":
                    repair += e.getCost();
                    break;

                case "MAINTAINANCE":
                case "MAINTENANCE":
                case "OTHER":
                    other += e.getCost();
                    break;
            }
        }

        TractorExpenseSummaryDTO dto = new TractorExpenseSummaryDTO();
        dto.setFuelExpense(fuel);
        dto.setRepairExpense(repair);
        dto.setOtherExpense(other);
        dto.setTotalExpense(fuel + repair + other);

        return dto;
    }

    public List<TractorExpenseDTO> getExpensesByFilter(UUID userId, Long farmerId, Integer year, Integer month) {
        farmerAccessService.requireOwnFarmer(userId, farmerId);

        List<TractorExpense> expenses;
        if (year != null && month == null) {
            FinancialYear fy = new FinancialYear(year);
            expenses = expenseRepository.findByFarmerIdAndExpenseDateBetween(farmerId, fy.start(), fy.end());
        } else {
            expenses = expenseRepository.findExpensesFlexible(farmerId, year, month);
        }

        return expenses.stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    // ✅ Map Entity → DTO
    private TractorExpenseDTO mapToDTO(TractorExpense expense) {
        TractorExpenseDTO dto = new TractorExpenseDTO();
        dto.setId(expense.getId());
        dto.setTractorId(expense.getTractor() == null ? null : expense.getTractor().getId());
        dto.setEquipment(expense.getEquipment());
        dto.setFarmerId(expense.getFarmer().getId());
        dto.setExpenseDate(expense.getExpenseDate());
        dto.setType(expense.getType());
        dto.setLitres(expense.getLitres());
        dto.setCost(expense.getCost());
        dto.setNotes(expense.getNotes());
        return dto;
    }
}
