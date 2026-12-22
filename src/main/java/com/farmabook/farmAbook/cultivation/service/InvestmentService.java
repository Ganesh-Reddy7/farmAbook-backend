package com.farmabook.farmAbook.cultivation.service;

import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.cultivation.dto.InvestmentCreateRequestDTO;
import com.farmabook.farmAbook.cultivation.dto.InvestmentDTO;
import com.farmabook.farmAbook.cultivation.dto.InvestmentWithWorkersRequestDTO;
import com.farmabook.farmAbook.cultivation.dto.WorkerInputDTO;
import com.farmabook.farmAbook.cultivation.dto.YearlyInvestmentSummaryDTO;
import com.farmabook.farmAbook.cultivation.entity.Investment;
import com.farmabook.farmAbook.cultivation.entity.ParcelCropCycle;
import com.farmabook.farmAbook.cultivation.entity.Worker;
import com.farmabook.farmAbook.cultivation.repository.InvestmentRepository;
import com.farmabook.farmAbook.cultivation.repository.ParcelCropCycleRepository;
import com.farmabook.farmAbook.cultivation.repository.WorkerRepository;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.repository.FarmerRepository;
import com.farmabook.farmAbook.legacy.entity.ReturnEntry;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.ArrayList;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class InvestmentService {

    @Autowired private InvestmentRepository investmentRepository;
    @Autowired private FarmerRepository farmerRepository;
    @Autowired private WorkerRepository workerRepository;
    @Autowired private ParcelCropCycleRepository parcelCropCycleRepository;

    // ---- Create investment without workers ----
    @Transactional
    public InvestmentDTO createInvestment(UUID userId, Double amount, InvestmentCreateRequestDTO dto) {
        Farmer farmer = getOwnedFarmer(userId);
        ParcelCropCycle cycle = getOwnedCycle(farmer, dto.getCycleId());

        Investment investment = new Investment();
        investment.setAmount(amount);
        investment.setRemainingAmount(amount);
        investment.setDescription(dto.getDescription());
        investment.setFarmer(farmer);
        investment.setCropCycle(cycle);
        if (dto.getDate() != null && !dto.getDate().isBlank()) {
            investment.setDate(LocalDate.parse(dto.getDate()));
        }

        Investment saved = investmentRepository.save(investment);
        recalculateCycleFinancials(cycle);

        return mapToDTO(saved);
    }

    // ---- Create investment with workers — amount is derived from the sum of worker wages ----
    @Transactional
    public InvestmentDTO createInvestmentWithWorkers(UUID userId, InvestmentWithWorkersRequestDTO dto) {
        Farmer farmer = getOwnedFarmer(userId);
        ParcelCropCycle cycle = getOwnedCycle(farmer, dto.getCycleId());

        Investment investment = new Investment();
        investment.setDescription(dto.getDescription());
        investment.setFarmer(farmer);
        investment.setCropCycle(cycle);
        if (dto.getDate() != null && !dto.getDate().isBlank()) {
            investment.setDate(LocalDate.parse(dto.getDate()));
        }

        Double totalWages = dto.getWorkers().stream()
                .map(WorkerInputDTO::getWage)
                .filter(Objects::nonNull)
                .mapToDouble(Double::doubleValue)
                .sum();

        investment.setAmount(totalWages);
        investment.setRemainingAmount(totalWages);

        Investment saved = investmentRepository.save(investment);

        for (WorkerInputDTO w : dto.getWorkers()) {
            Worker worker = new Worker();
            worker.setName(w.getName());
            worker.setRole(w.getRole());
            worker.setWage(w.getWage());
            worker.setPaymentDone(false);
            worker.setInvestment(saved);
            workerRepository.save(worker);
        }

        recalculateCycleFinancials(cycle);
        return mapToDTO(saved);
    }

    // ---- Get all investments for the logged-in farmer ----
    @Transactional(readOnly = true)
    public List<InvestmentDTO> getMyInvestments(UUID userId) {
        Farmer farmer = getOwnedFarmer(userId);
        return investmentRepository.findByFarmer_FarmerIdAndIsActiveTrue(farmer.getFarmerId())
                .stream().map(this::mapToDTO).collect(Collectors.toList());
    }

    // ---- Get one investment — ownership enforced ----
    @Transactional(readOnly = true)
    public InvestmentDTO getInvestmentById(UUID userId, UUID investmentId) {
        Farmer farmer = getOwnedFarmer(userId);
        Investment inv = investmentRepository.findByInvestmentId(investmentId)
                .orElseThrow(() -> new RuntimeException("Investment not found"));

        if (!inv.getFarmer().getFarmerId().equals(farmer.getFarmerId())) {
            throw new AccessDeniedException("You do not have permission to view this investment");
        }
        return mapToDTO(inv);
    }

    // ---- Soft-delete ----
    @Transactional
    public void deleteInvestment(UUID userId, UUID investmentId) {
        Farmer farmer = getOwnedFarmer(userId);
        Investment inv = investmentRepository.findByInvestmentId(investmentId)
                .orElseThrow(() -> new RuntimeException("Investment not found"));

        if (!inv.getFarmer().getFarmerId().equals(farmer.getFarmerId())) {
            throw new AccessDeniedException("You do not have permission to delete this investment");
        }

        if (!Boolean.TRUE.equals(inv.getIsActive())) return; // idempotent

        inv.setIsActive(false);
        investmentRepository.save(inv);
        recalculateCycleFinancials(inv.getCropCycle());
    }

    // ---- Investments in a financial year (April 1 – March 31), for the logged-in farmer ----
    @Transactional(readOnly = true)
    public List<InvestmentDTO> getMyInvestmentsByFinancialYear(UUID userId, int year) {
        Farmer farmer = getOwnedFarmer(userId);
        LocalDate start = LocalDate.of(year, 4, 1);
        LocalDate end = LocalDate.of(year + 1, 3, 31);
        return investmentRepository.findByFarmer_FarmerIdAndDateBetweenAndIsActiveTrue(farmer.getFarmerId(), start, end)
                .stream().map(this::mapToDTO).collect(Collectors.toList());
    }

    // ---- Yearly summary across a range of years ----
    @Transactional(readOnly = true)
    public List<YearlyInvestmentSummaryDTO> getYearlySummary(UUID userId, int startYear, int endYear) {
        Farmer farmer = getOwnedFarmer(userId);
        List<YearlyInvestmentSummaryDTO> summaries = new ArrayList<>();
        for (int year = startYear; year <= endYear; year++) {
            LocalDate start = LocalDate.of(year, 4, 1);
            LocalDate end = LocalDate.of(year + 1, 3, 31);
            Double total = investmentRepository
                    .findByFarmer_FarmerIdAndDateBetweenAndIsActiveTrue(
                            farmer.getFarmerId(), start, end)
                    .stream()
                    .map(Investment::getAmount)
                    .filter(Objects::nonNull)
                    .mapToDouble(Double::doubleValue)
                    .sum();

            summaries.add(new YearlyInvestmentSummaryDTO(year, total));
        }
        return summaries;
    }

    // ---- Investments for a specific crop cycle ----
    @Transactional(readOnly = true)
    public List<InvestmentDTO> getInvestmentsByCycle(UUID userId, UUID cycleId) {
        Farmer farmer = getOwnedFarmer(userId);
        getOwnedCycle(farmer, cycleId); // validates ownership, throws if not theirs
        return investmentRepository.findByCropCycle_CycleIdAndIsActiveTrue(cycleId)
                .stream().map(this::mapToDTO).collect(Collectors.toList());
    }

    // ---- Investments for a cycle within a financial year ----
    @Transactional(readOnly = true)
    public List<InvestmentDTO> getInvestmentsByCycleAndYear(UUID userId, UUID cycleId, int year) {
        Farmer farmer = getOwnedFarmer(userId);
        getOwnedCycle(farmer, cycleId);
        LocalDate start = LocalDate.of(year, 4, 1);
        LocalDate end = LocalDate.of(year + 1, 3, 31);
        return investmentRepository
                .findByCropCycle_CycleIdAndFarmer_FarmerIdAndDateBetweenAndIsActiveTrue(cycleId, farmer.getFarmerId(), start, end)
                .stream().map(this::mapToDTO).collect(Collectors.toList());
    }

    // ------------------ HELPERS ------------------ //

    private Farmer getOwnedFarmer(UUID userId) {
        return farmerRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new RuntimeException("Farmer profile not found for user " + userId));
    }

    private ParcelCropCycle getOwnedCycle(Farmer farmer, UUID cycleId) {
        ParcelCropCycle cycle = parcelCropCycleRepository.findByCycleId(cycleId)
                .orElseThrow(() -> new IllegalArgumentException("Invalid crop cycle id"));

        if (!cycle.getParcel().getFarmer().getFarmerId().equals(farmer.getFarmerId())) {
            throw new AccessDeniedException("You do not have permission to use this crop cycle");
        }
        return cycle;
    }

    // Recalculates ParcelCropCycle.totalInvestment/remainingInvestment from active Investment rows.
    // NOTE: totalReturns/totalProduction still need ReturnEntry's actual fields — not wired here yet.
    public void recalculateCycleFinancials(ParcelCropCycle cycle) {
        BigDecimal totalInvestment = investmentRepository.sumByCropCycle_CycleId(cycle.getCycleId());
        cycle.setTotalInvestment(totalInvestment != null ? totalInvestment : BigDecimal.ZERO);
        cycle.setRemainingInvestment(
                cycle.getTotalInvestment().subtract(cycle.getTotalReturns() != null ? cycle.getTotalReturns() : BigDecimal.ZERO)
        );
        parcelCropCycleRepository.save(cycle);
    }

    @Transactional
    public void recalculateRemainingAmount(Investment investment) {

        Double totalPaid = investment.getWorkers().stream()
                .filter(Worker::isPaymentDone)
                .map(Worker::getWage)
                .filter(Objects::nonNull)
                .mapToDouble(Double::doubleValue)
                .sum();

        Double amount = investment.getAmount() != null
                ? investment.getAmount().doubleValue()
                : 0.0;

        investment.setRemainingAmount(amount - totalPaid);

        investmentRepository.save(investment);
    }

    private InvestmentDTO mapToDTO(Investment inv) {
        InvestmentDTO dto = new InvestmentDTO();
        dto.setInvestmentId(inv.getInvestmentId());
        dto.setAmount(inv.getAmount());
        dto.setRemainingAmount(inv.getRemainingAmount());
        dto.setDescription(inv.getDescription());
        dto.setDate(inv.getDate() != null ? inv.getDate().toString() : null);

        ParcelCropCycle cycle = inv.getCropCycle();
        if (cycle != null) {
            dto.setCycleId(cycle.getCycleId());
            dto.setCropName(cycle.getCrop().getCropName());
            String stateCode = cycle.getParcel().getState() != null ? cycle.getParcel().getState().getStateCode() : null;
            dto.setCropDisplayName(stateCode != null ? cycle.getCrop().getVernacularName(stateCode) : cycle.getCrop().getCropName());
            dto.setYear(cycle.getYear());
            dto.setSeason(cycle.getSeason());
        }
        return dto;
    }
}
