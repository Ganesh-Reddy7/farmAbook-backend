package com.farmabook.farmAbook.loan.service;

import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.loan.dto.LoanPaymentDTO;
import com.farmabook.farmAbook.loan.dto.LoanTransactionDTO;
import com.farmabook.farmAbook.loan.entity.LoanPayment;
import com.farmabook.farmAbook.loan.entity.LoanTransaction;
import com.farmabook.farmAbook.loan.exception.LoanNotFoundException;
import com.farmabook.farmAbook.loan.repository.LoanPaymentRepository;
import com.farmabook.farmAbook.loan.repository.LoanRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class LoanService {

    @Autowired
    private LoanRepository loanRepository;

    @Autowired
    private LoanPaymentRepository loanPaymentRepository;

    @Autowired
    private FarmerAccessService farmerAccessService;

    @Autowired
    private LoanCalculator loanCalculator;

    private static final String UPLOAD_DIR = "uploads/bonds/";

    // Loads a loan and checks that it belongs to the logged-in user's farmer
    private LoanTransaction getOwnedLoan(UUID userId, Long loanId) {
        LoanTransaction loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new LoanNotFoundException("Loan not found"));
        farmerAccessService.requireOwnFarmer(userId, loan.getFarmer().getId());
        return loan;
    }

    public LoanTransactionDTO createLoan(
            UUID userId,
            LoanTransactionDTO dto,
            MultipartFile bondImage
    ) throws IOException {

        Farmer farmer = farmerAccessService.requireOwnFarmer(userId, dto.getFarmerId());

        LoanTransaction loan = new LoanTransaction();
        loan.setFarmer(farmer);
        loan.setPrincipal(dto.getPrincipal());
        loan.setUpdatedPrincipal(dto.getPrincipal());
        loan.setRemainingPrincipal(dto.getPrincipal());
        loan.setAmountPaid(0.0);

        loan.setInterestRate(dto.getInterestRate()); // % per month
        loan.setStartDate(dto.getStartDate() != null ? dto.getStartDate() : LocalDate.now());
        loan.setLastCompoundedDate(loan.getStartDate());

        loan.setSource(dto.getSource());
        loan.setGiven(dto.getIsGiven());
        loan.setDescription(dto.getDescription());
        loan.setClosed(false);

        if (dto.getMaturityPeriodYears() != null && dto.getMaturityPeriodYears() > 0) {
            loan.setMaturityPeriodYears(dto.getMaturityPeriodYears());
            loan.setNextMaturityDate(
                    loan.getStartDate().plusYears(dto.getMaturityPeriodYears())
            );
        }

        if (bondImage != null && !bondImage.isEmpty()) {
            Files.createDirectories(Paths.get(UPLOAD_DIR));
            String safeName = UUID.randomUUID() + "_" + bondImage.getOriginalFilename();
            Path path = Paths.get(UPLOAD_DIR, safeName);
            bondImage.transferTo(path.toFile());
            loan.setBondImagePath(path.toString());
        }

        return mapToDTO(loanRepository.save(loan), List.of());
    }
    @Transactional
    public LoanTransactionDTO makePayment(UUID userId, LoanPaymentDTO paymentDTO) {

        LoanTransaction loan = getOwnedLoan(userId, paymentDTO.getId());

        if (isClosed(loan))
            throw new IllegalStateException("Loan already closed");

        if (paymentDTO.getAmount() == null || paymentDTO.getAmount() <= 0)
            throw new IllegalArgumentException("Payment amount must be > 0");

        LocalDate today = LocalDate.now();
        LocalDate paidOn = paymentDTO.getPaymentDate() != null ? paymentDTO.getPaymentDate() : today;
        // The user's date can be a day ahead of the server's
        if (paidOn.isAfter(today.plusDays(1)))
            throw new IllegalArgumentException("Payment date cannot be in the future");
        if (loan.getStartDate() != null && paidOn.isBefore(loan.getStartDate()))
            throw new IllegalArgumentException("Payment date cannot be before the loan started");

        LoanPayment payment = new LoanPayment();
        payment.setLoan(loan);
        payment.setAmount(paymentDTO.getAmount());
        payment.setPaymentDate(paidOn);

        List<LoanPayment> payments = new ArrayList<>(loanPaymentRepository.findByLoanId(loan.getId()));
        payments.add(payment);

        // An earlier date also changes how later payments are divided
        LoanCalculator.Balance balance = balanceToday(loan, payments);
        for (LoanCalculator.PaymentSplit split : balance.payments()) {
            split.payment().setInterestPaid(split.interestPaid());
            split.payment().setPrincipalPaid(split.principalPaid());
        }
        loanPaymentRepository.saveAll(payments);

        loan.setAmountPaid((loan.getAmountPaid() == null ? 0 : loan.getAmountPaid()) + payment.getAmount());
        storeBalance(loan, balance);

        if (balance.paidOff()) {
            loan.setClosed(true);
            loan.setEndDate(paidOn);
        }

        return mapToDTO(loanRepository.save(loan), payments);
    }

    /** Interest due today that is not part of the principal. Closed loans earn none. */
    public double calculateCurrentInterest(UUID userId, Long loanId) {
        LoanTransaction loan = getOwnedLoan(userId, loanId);
        return isClosed(loan) ? 0 : balanceToday(loan, loanPaymentRepository.findByLoanId(loanId)).interest();
    }

    public List<LoanTransactionDTO> getLoansByFarmer(UUID userId, Long farmerId) {
        farmerAccessService.requireOwnFarmer(userId, farmerId);
        return toDTOs(farmerId, loanRepository.findByFarmerId(farmerId));
    }

    public List<LoanTransactionDTO> getLoansByFarmerAndType(
            UUID userId,
            Long farmerId,
            Boolean isGiven
    ) {
        farmerAccessService.requireOwnFarmer(userId, farmerId);
        return toDTOs(farmerId, loanRepository.findByFarmerIdAndIsGiven(farmerId, isGiven));
    }

    private List<LoanTransactionDTO> toDTOs(Long farmerId, List<LoanTransaction> loans) {
        // All payments at once, not one query per loan
        Map<Long, List<LoanPayment>> payments = loanPaymentRepository.findByLoan_Farmer_Id(farmerId)
                .stream()
                .collect(Collectors.groupingBy(p -> p.getLoan().getId()));
        return loans.stream()
                .map(loan -> mapToDTO(loan, payments.getOrDefault(loan.getId(), List.of())))
                .collect(Collectors.toList());
    }

    @Transactional
    public LoanTransactionDTO closeLoan(UUID userId, Long loanId) {

        LoanTransaction loan = getOwnedLoan(userId, loanId);

        if (isClosed(loan))
            throw new IllegalStateException("Loan already closed");

        List<LoanPayment> payments = loanPaymentRepository.findByLoanId(loanId);
        LoanCalculator.Balance balance = balanceToday(loan, payments);

        storeBalance(loan, balance);
        loan.setFinalInterest(balance.interest());
        loan.setRemainingPrincipal(0.0);
        loan.setClosed(true);
        loan.setEndDate(LocalDate.now());

        return mapToDTO(loanRepository.save(loan), payments);
    }

    private LoanCalculator.Balance balanceToday(LoanTransaction loan, List<LoanPayment> payments) {
        return loanCalculator.balanceOn(LocalDate.now(), loan, payments);
    }

    // Reads always recalculate; these columns keep the state of the last change
    private void storeBalance(LoanTransaction loan, LoanCalculator.Balance balance) {
        loan.setRemainingPrincipal(balance.principal());
        loan.setUpdatedPrincipal(loan.getPrincipal() + balance.addedInterest());
        loan.setLastCompoundedDate(balance.lastMaturityDate());
        loan.setNextMaturityDate(balance.nextMaturityDate());
        loan.setNearMaturity(isNear(balance.nextMaturityDate()));
    }

    private boolean isClosed(LoanTransaction loan) {
        return Boolean.TRUE.equals(loan.getClosed());
    }

    private boolean isNear(LocalDate maturityDate) {
        return maturityDate != null && ChronoUnit.DAYS.between(LocalDate.now(), maturityDate) <= 30;
    }

    /** Open loans show today's balance. Closed loans keep the figures they were closed with. */
    private LoanTransactionDTO mapToDTO(LoanTransaction loan, List<LoanPayment> payments) {
        LoanTransactionDTO dto = new LoanTransactionDTO();
        dto.setId(loan.getId());
        dto.setFarmerId(loan.getFarmer().getId());
        dto.setPrincipal(loan.getPrincipal());
        dto.setUpdatedPrincipal(loan.getUpdatedPrincipal());
        dto.setRemainingPrincipal(loan.getRemainingPrincipal());
        dto.setAmountPaid(loan.getAmountPaid());
        dto.setInterestRate(loan.getInterestRate());
        dto.setStartDate(loan.getStartDate());
        dto.setLastCompoundedDate(loan.getLastCompoundedDate());
        dto.setEndDate(loan.getEndDate());
        dto.setFinalInterest(loan.getFinalInterest());
        dto.setIsClosed(loan.getClosed());
        dto.setIsGiven(loan.getGiven());
        dto.setSource(loan.getSource());
        dto.setDescription(loan.getDescription());
        dto.setBondImagePath(loan.getBondImagePath());
        dto.setMaturityPeriodYears(loan.getMaturityPeriodYears());
        dto.setNextMaturityDate(loan.getNextMaturityDate());
        if (isClosed(loan)) {
            dto.setNearMaturity(false);
            dto.setCurrentInterest(0.0);
            return dto;
        }

        LoanCalculator.Balance balance = balanceToday(loan, payments);
        dto.setRemainingPrincipal(balance.principal());
        dto.setUpdatedPrincipal((loan.getPrincipal() == null ? 0 : loan.getPrincipal()) + balance.addedInterest());
        dto.setCurrentInterest(balance.interest());
        dto.setLastCompoundedDate(balance.lastMaturityDate());
        dto.setNextMaturityDate(balance.nextMaturityDate());
        dto.setNearMaturity(isNear(balance.nextMaturityDate()));
        return dto;
    }


    public List<LoanPayment> getPaymentEntitiesByLoanId(UUID userId, Long loanId) {
        getOwnedLoan(userId, loanId);
        return loanPaymentRepository.findByLoanId(loanId);
    }

    public List<LoanPaymentDTO> getPaymentsByLoanId(UUID userId, Long loanId) {
        LoanTransaction loan = getOwnedLoan(userId, loanId);
        List<LoanPayment> payments = loanPaymentRepository.findByLoanId(loanId);

        if (isClosed(loan)) {
            return payments.stream()
                    .map(p -> toPaymentDTO(p, p.getInterestPaid(), p.getPrincipalPaid()))
                    .collect(Collectors.toList());
        }
        return balanceToday(loan, payments).payments().stream()
                .map(split -> toPaymentDTO(split.payment(), split.interestPaid(), split.principalPaid()))
                .collect(Collectors.toList());
    }

    private LoanPaymentDTO toPaymentDTO(LoanPayment payment, Double interestPaid, Double principalPaid) {
        LoanPaymentDTO dto = new LoanPaymentDTO();
        dto.setId(payment.getId());
        dto.setAmount(payment.getAmount());
        dto.setInterestPaid(interestPaid);
        dto.setPrincipalPaid(principalPaid);
        dto.setPaymentDate(payment.getPaymentDate());
        return dto;
    }
}
