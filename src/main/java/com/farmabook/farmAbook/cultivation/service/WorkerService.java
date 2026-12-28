package com.farmabook.farmAbook.cultivation.service;

import com.farmabook.farmAbook.cultivation.dto.WorkerDTO;
import com.farmabook.farmAbook.cultivation.entity.Investment;
import com.farmabook.farmAbook.cultivation.entity.Worker;
import com.farmabook.farmAbook.cultivation.repository.InvestmentRepository;
import com.farmabook.farmAbook.cultivation.repository.WorkerRepository;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.repository.FarmerRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class WorkerService {

    @Autowired private WorkerRepository workerRepository;
    @Autowired private InvestmentRepository investmentRepository;
    @Autowired private FarmerRepository farmerRepository;
    @Autowired private CropCycleTotalsService cropCycleTotalsService;

    // ---- Add a single worker to an existing investment ----
    @Transactional
    public WorkerDTO createWorker(UUID userId, UUID investmentId, WorkerDTO dto) {
        Investment investment = getOwnedInvestment(userId, investmentId);
        validateWageWithinBudget(investment, dto.getWage(), null);

        Worker worker = new Worker();
        worker.setName(dto.getName());
        worker.setRole(dto.getRole());
        worker.setWage(dto.getWage());
        worker.setPaymentDone(false);
        worker.setInvestment(investment);

        Worker saved = workerRepository.save(worker);
        recalculateInvestmentAndCycle(investment);

        return mapToDTO(saved);
    }

    // ---- Bulk add workers to an investment, validating total wage budget ----
    @Transactional
    public List<WorkerDTO> addWorkersToInvestment(UUID userId, UUID investmentId, List<WorkerDTO> workerDTOs) {
        Investment investment = getOwnedInvestment(userId, investmentId);

        Double existingAssigned = workerRepository
                .findByInvestment_InvestmentId(investmentId)
                .stream()
                .map(Worker::getWage)
                .filter(Objects::nonNull)
                .mapToDouble(Double::doubleValue)
                .sum();

        Double totalNew = workerDTOs.stream()
                .map(WorkerDTO::getWage)
                .filter(Objects::nonNull)
                .mapToDouble(Double::doubleValue)
                .sum();

        Double amount = investment.getAmount() != null
                ? investment.getAmount().doubleValue()
                : 0.0;

        Double totalAssigned = existingAssigned + totalNew;

        if (totalAssigned > amount) {
            throw new IllegalArgumentException(
                    String.format(
                            "Total assigned wages (%.2f existing + %.2f new = %.2f) exceed investment amount (%.2f)",
                            existingAssigned,
                            totalNew,
                            totalAssigned,
                            amount
                    )
            );
        }

        List<Worker> workers = workerDTOs.stream().map(dto -> {
            Worker w = new Worker();
            w.setName(dto.getName());
            w.setRole(dto.getRole());
            w.setWage(dto.getWage());
            w.setPaymentDone(false);
            w.setInvestment(investment);
            return w;
        }).collect(Collectors.toList());

        List<Worker> saved = workerRepository.saveAll(workers);
        recalculateInvestmentAndCycle(investment);

        return saved.stream().map(this::mapToDTO).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<WorkerDTO> getWorkersByInvestment(UUID userId, UUID investmentId) {
        getOwnedInvestment(userId, investmentId); // validates ownership
        return workerRepository.findByInvestment_InvestmentId(investmentId)
                .stream().map(this::mapToDTO).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<WorkerDTO> getMyWorkers(UUID userId) {
        return workerRepository.findForFarmer(getOwnedFarmer(userId).getFarmerId())
                .stream().map(this::mapToDTO).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public WorkerDTO getWorkerById(UUID userId, UUID workerId) {
        Worker worker = getOwnedWorker(userId, workerId);
        return mapToDTO(worker);
    }

    @Transactional
    public void deleteWorker(UUID userId, UUID workerId) {
        Worker worker = getOwnedWorker(userId, workerId);
        Investment investment = worker.getInvestment();

        workerRepository.delete(worker);
        recalculateInvestmentAndCycle(investment);
    }

    @Transactional
    public WorkerDTO updatePaymentStatus(UUID userId, UUID workerId, boolean paymentDone) {
        Worker worker = getOwnedWorker(userId, workerId);

        worker.setPaymentDone(paymentDone);
        Worker saved = workerRepository.save(worker);

        recalculateInvestmentAndCycle(worker.getInvestment());
        return mapToDTO(saved);
    }

    @Transactional
    public List<WorkerDTO> updateWorkersPaymentStatus(UUID userId, UUID investmentId, List<UUID> workerIds, boolean paymentDone) {
        Investment investment = getOwnedInvestment(userId, investmentId);

        List<Worker> workers = workerIds.stream()
                .map(id -> workerRepository.findByWorkerId(id)
                        .orElseThrow(() -> new RuntimeException("Worker not found: " + id)))
                .collect(Collectors.toList());

        for (Worker worker : workers) {
            if (!worker.getInvestment().getInvestmentId().equals(investmentId)) {
                throw new IllegalArgumentException(
                        "Worker " + worker.getWorkerId() + " does not belong to investment " + investmentId);
            }
            worker.setPaymentDone(paymentDone);
        }

        List<Worker> saved = workerRepository.saveAll(workers);
        recalculateInvestmentAndCycle(investment);

        return saved.stream().map(this::mapToDTO).collect(Collectors.toList());
    }

    // ------------------ HELPERS ------------------ //

    private Farmer getOwnedFarmer(UUID userId) {
        return farmerRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new RuntimeException("Farmer profile not found for user " + userId));
    }

    private Investment getOwnedInvestment(UUID userId, UUID investmentId) {
        Farmer farmer = getOwnedFarmer(userId);
        Investment investment = investmentRepository.findByInvestmentId(investmentId)
                .orElseThrow(() -> new RuntimeException("Investment not found"));

        if (!investment.getFarmer().getFarmerId().equals(farmer.getFarmerId())) {
            throw new AccessDeniedException("You do not have permission to modify this investment");
        }
        return investment;
    }

    private Worker getOwnedWorker(UUID userId, UUID workerId) {
        Farmer farmer = getOwnedFarmer(userId);
        Worker worker = workerRepository.findByWorkerId(workerId)
                .orElseThrow(() -> new RuntimeException("Worker not found"));

        if (!worker.getInvestment().getFarmer().getFarmerId().equals(farmer.getFarmerId())) {
            throw new AccessDeniedException("You do not have permission to modify this worker");
        }
        return worker;
    }

    private void validateWageWithinBudget(
            Investment investment,
            Double newWage,
            UUID excludingWorkerId) {

        Double existingAssigned = workerRepository
                .findByInvestment_InvestmentId(investment.getInvestmentId())
                .stream()
                .filter(w -> excludingWorkerId == null
                        || !w.getWorkerId().equals(excludingWorkerId))
                .map(Worker::getWage)
                .filter(Objects::nonNull)
                .mapToDouble(Double::doubleValue)
                .sum();

        Double amount = investment.getAmount() != null
                ? investment.getAmount().doubleValue()
                : 0.0;

        Double wage = newWage != null
                ? newWage
                : 0.0;

        Double totalAssigned = existingAssigned + wage;

        if (totalAssigned > amount) {
            throw new IllegalArgumentException(
                    String.format(
                            "Wage (%.2f) would push total assigned wages to %.2f, exceeding investment amount (%.2f)",
                            wage,
                            totalAssigned,
                            amount
                    )
            );
        }
    }

    // remainingAmount = sum of UNPAID worker wages (matches the original computation style)
    // remainingAmount = sum of UNPAID worker wages
    private void recalculateInvestmentAndCycle(Investment investment) {

        Double remaining = workerRepository
                .findByInvestment_InvestmentId(investment.getInvestmentId())
                .stream()
                .filter(w -> !w.isPaymentDone())
                .map(Worker::getWage)
                .filter(Objects::nonNull)
                .mapToDouble(Double::doubleValue)
                .sum();

        investment.setRemainingAmount(remaining);
        investmentRepository.save(investment);

        cropCycleTotalsService.recalculate(investment.getCropCycle());
    }

    private WorkerDTO mapToDTO(Worker w) {
        WorkerDTO dto = new WorkerDTO();
        dto.setWorkerId(w.getWorkerId());
        dto.setInvestmentId(w.getInvestment() != null ? w.getInvestment().getInvestmentId() : null);
        dto.setName(w.getName());
        dto.setRole(w.getRole());
        dto.setWage(w.getWage());
        dto.setPaymentDone(w.isPaymentDone());
        return dto;
    }
}