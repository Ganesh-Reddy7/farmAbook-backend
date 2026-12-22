package com.farmabook.farmAbook.loan.service;

import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.loan.dto.InterestCalculationHistoryDTO;
import com.farmabook.farmAbook.loan.dto.InterestCalculatorRequest;
import com.farmabook.farmAbook.loan.dto.InterestCalculatorResponse;
import com.farmabook.farmAbook.loan.entity.InterestCalculationHistory;
import com.farmabook.farmAbook.loan.exception.LoanNotFoundException;
import com.farmabook.farmAbook.loan.repository.InterestCalculationHistoryRepository;

import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class InterestCalculatorService {

    @Autowired
    private InterestCalculationHistoryRepository historyRepository;

    @Autowired
    private FarmerAccessService farmerAccessService;

    public static class InterestDuration {
        int months;
        int days;

        InterestDuration(int months, int days) {
            this.months = months;
            this.days = days;
        }
    }

    private InterestDuration calculateDuration(LocalDate start, LocalDate end) {

        if (end.isBefore(start)) {
            return new InterestDuration(0, 0);
        }

        int months = 0;
        LocalDate temp = start;

        // Count full calendar months
        while (!temp.plusMonths(1).isAfter(end)) {
            temp = temp.plusMonths(1);
            months++;
        }

        // Remaining days after full months
        int days = (int) ChronoUnit.DAYS.between(temp, end);

        return new InterestDuration(months, days);
    }


    public InterestCalculatorResponse calculateSimpleInterest(
            UUID userId,
            InterestCalculatorRequest req
    ) {
        validate(req);
        checkRequestFarmer(userId, req);

        double principal = req.getPrincipal();
        double monthlyRate = req.getRate() / 100.0;

        InterestDuration d = calculateDuration(
                req.getStartDate(),
                req.getEndDate()
        );

        double monthlyInterest = principal * monthlyRate;
        double dailyInterest = monthlyInterest / 30;

        double interest =
                (monthlyInterest * d.months) +
                        (dailyInterest * d.days);

        double total = principal + interest;

        saveHistory(req, "SIMPLE", interest, total);
        return buildResponse("SIMPLE", interest, total);
    }



    public InterestCalculatorResponse calculateCompoundInterest(
            UUID userId,
            InterestCalculatorRequest req
    ) {
        validate(req);
        checkRequestFarmer(userId, req);

        double principal = req.getPrincipal();
        double monthlyRate = req.getRate() / 100.0;

        InterestDuration d = calculateDuration(
                req.getStartDate(),
                req.getEndDate()
        );

        int frequency = req.getCompoundingFrequency() != null ? req.getCompoundingFrequency() : 12;

        int monthsPerPeriod = 12 / frequency;

        int fullPeriods = d.months / monthsPerPeriod;

        double ratePerPeriod = (monthlyRate * 12) / frequency;

        double amountAfterCompounding = principal * Math.pow(1 + ratePerPeriod, fullPeriods);

        int remainingMonths = d.months % monthsPerPeriod;

        double amountAfterRemainingMonths = amountAfterCompounding * (1 + monthlyRate * remainingMonths);

        double dailyRate = monthlyRate / 30;
        double finalAmount = amountAfterRemainingMonths + (amountAfterRemainingMonths * dailyRate * d.days);

        double interest = finalAmount - principal;

        saveHistory(req, "COMPOUND", interest, finalAmount);
        return buildResponse("COMPOUND", interest, finalAmount);
    }



    private double calculateMonths(LocalDate start, LocalDate end) {
        long days = ChronoUnit.DAYS.between(start, end);
        return Math.floor(days / 30.0);
    }

    // farmerId is optional here; when sent, it must be the caller's own
    private void checkRequestFarmer(UUID userId, InterestCalculatorRequest req) {
        if (req.getFarmerId() != null) {
            farmerAccessService.requireOwnFarmer(userId, req.getFarmerId());
        }
    }

    private void validate(InterestCalculatorRequest req) {

        if (req.getPrincipal() == null || req.getPrincipal() <= 0)
            throw new IllegalArgumentException("Principal must be > 0");

        if (req.getRate() == null || req.getRate() <= 0)
            throw new IllegalArgumentException("Rate must be > 0");

        if (req.getStartDate() == null || req.getEndDate() == null)
            throw new IllegalArgumentException("Start date & end date required");

        if (req.getEndDate().isBefore(req.getStartDate()))
            throw new IllegalArgumentException("End date must be after start date");
    }

    private void saveHistory(
            InterestCalculatorRequest req,
            String type,
            double interest,
            double total
    ) {
        InterestCalculationHistory h = new InterestCalculationHistory();
        h.setCalculationType(type);
        h.setPrincipal(req.getPrincipal());
        h.setRate(req.getRate());
        h.setStartDate(req.getStartDate());
        h.setEndDate(req.getEndDate());
        h.setCompoundingFrequency(req.getCompoundingFrequency());
        h.setInterestAmount(round(interest));
        h.setTotalAmount(round(total));
        h.setCalculationDate(LocalDate.now());
        h.setFarmerId(req.getFarmerId());

        historyRepository.save(h);
    }

    private InterestCalculatorResponse buildResponse(
            String type,
            double interest,
            double total
    ) {
        InterestCalculatorResponse res = new InterestCalculatorResponse();
        res.setType(type);
        res.setInterest(round(interest));
        res.setTotalAmount(round(total));
        return res;
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    public List<InterestCalculationHistoryDTO> getHistoryByFarmerAndType(
            UUID userId,
            Long farmerId,
            String calculationType
    ) {
        farmerAccessService.requireOwnFarmer(userId, farmerId);
        return historyRepository.findByFarmerIdAndCalculationType(farmerId, calculationType.toUpperCase())
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    public List<InterestCalculationHistoryDTO> getHistoryByFarmerId(
            UUID userId,
            Long farmerId
    ) {
        farmerAccessService.requireOwnFarmer(userId, farmerId);
        return historyRepository.findByFarmerId(farmerId)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }


    private InterestCalculationHistoryDTO mapToDTO(
            InterestCalculationHistory h
    ) {
        InterestCalculationHistoryDTO dto = new InterestCalculationHistoryDTO();
        dto.setId(h.getId());
        dto.setCalculationType(h.getCalculationType());
        dto.setPrincipal(h.getPrincipal());
        dto.setRate(h.getRate());
        dto.setStartDate(h.getStartDate());
        dto.setEndDate(h.getEndDate());
        dto.setCompoundingFrequency(h.getCompoundingFrequency());
        dto.setInterestAmount(h.getInterestAmount());
        dto.setTotalAmount(h.getTotalAmount());
        dto.setCalculationDate(h.getCalculationDate());
        dto.setFarmerId(h.getFarmerId());
        return dto;
    }
    public void deleteHistoryById(UUID userId, Long historyId) {
        InterestCalculationHistory history = historyRepository.findById(historyId)
                .orElseThrow(() -> new LoanNotFoundException("Interest calculation history not found"));
        farmerAccessService.requireOwnFarmer(userId, history.getFarmerId());

        historyRepository.deleteById(historyId);
    }

    @Transactional
    public void deleteHistoryByFarmerAndType(UUID userId, Long farmerId, String calculationType) {
        farmerAccessService.requireOwnFarmer(userId, farmerId);
        boolean exists = historyRepository.existsByFarmerIdAndCalculationType(farmerId, calculationType.toUpperCase());
        if (!exists) {
            throw new LoanNotFoundException(
                    "No interest calculation history found for given farmer and type"
            );
        }
        historyRepository.deleteByFarmerIdAndCalculationType(
                farmerId,
                calculationType.toUpperCase()
        );
    }
    @Transactional
    public void deleteByFarmerId(UUID userId, Long farmerId) {
        farmerAccessService.requireOwnFarmer(userId, farmerId);

        boolean exists = historyRepository.existsByFarmerId(farmerId);
        if (!exists) {
            throw new LoanNotFoundException(
                    "No interest calculation history found for given farmer"
            );
        }
        historyRepository.deleteByFarmerId(farmerId);
    }

}
