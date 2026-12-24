package com.farmabook.farmAbook.loan.service;

import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.loan.dto.LoanPaymentDTO;
import com.farmabook.farmAbook.loan.dto.LoanTransactionDTO;
import com.farmabook.farmAbook.loan.dto.SummaryDTO;
import com.farmabook.farmAbook.loan.entity.LoanPayment;
import com.farmabook.farmAbook.loan.repository.LoanPaymentRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class SummaryService {

    @Autowired
    private LoanPaymentRepository loanPaymentRepository;

    @Autowired
    private LoanService loanService;

    @Autowired
    private FarmerAccessService farmerAccessService;

    public SummaryDTO getFarmerSummary(UUID userId, Long farmerId) {
        farmerAccessService.requireOwnFarmer(userId, farmerId);

        SummaryDTO summary = new SummaryDTO();

        // Loans given and loans taken
        List<LoanTransactionDTO> loansGiven = loanService.getLoansByFarmerAndType(userId, farmerId, true);
        List<LoanTransactionDTO> loansTaken = loanService.getLoansByFarmerAndType(userId, farmerId, false);

        // Totals
        summary.setTotalLoansGiven(loansGiven.stream().mapToDouble(LoanTransactionDTO::getPrincipal).sum());
        summary.setTotalLoansTaken(loansTaken.stream().mapToDouble(LoanTransactionDTO::getPrincipal).sum());

        summary.setTotalAmountPaid(
                Stream.concat(loansGiven.stream(), loansTaken.stream())
                        .mapToDouble(LoanTransactionDTO::getAmountPaid)
                        .sum()
        );

        summary.setTotalRemainingPrincipal(
                Stream.concat(loansGiven.stream(), loansTaken.stream())
                        .mapToDouble(LoanTransactionDTO::getRemainingPrincipal)
                        .sum()
        );

        // ✅ Interest to be received (loans given)
        double interestToReceive = loansGiven.stream()
                .mapToDouble(LoanTransactionDTO::getCurrentInterest)
                .sum();

        // ✅ Interest to be paid (loans taken)
        double interestToPay = loansTaken.stream()
                .mapToDouble(LoanTransactionDTO::getCurrentInterest)
                .sum();

        summary.setInterestToReceive(interestToReceive);
        summary.setInterestToPay(interestToPay);

        summary.setTotalLoansGivenCount(loansGiven.size());
        summary.setTotalLoansTakenCount(loansTaken.size());

        // Near maturity loans
        List<LoanTransactionDTO> nearMaturity = loansGiven.stream()
                .filter(LoanTransactionDTO::getNearMaturity)
                .collect(Collectors.toList());
        summary.setNearMaturityLoans(nearMaturity);

        // Recent payments (last 5)
        List<LoanPaymentDTO> recentPayments = loanPaymentRepository
                .findTop5ByLoan_Farmer_IdOrderByPaymentDateDesc(farmerId)
                .stream()
                .map(this::mapPaymentToDTO)
                .collect(Collectors.toList());
        summary.setRecentPayments(recentPayments);

        return summary;
    }

    public LoanPaymentDTO mapPaymentToDTO(LoanPayment payment) {
        LoanPaymentDTO dto = new LoanPaymentDTO();
        dto.setId(payment.getId());
        dto.setLoanId(payment.getLoan().getId());
        dto.setAmount(payment.getAmount());
        dto.setPrincipalPaid(payment.getPrincipalPaid());
        dto.setInterestPaid(payment.getInterestPaid());
        dto.setPaymentDate(payment.getPaymentDate());
        return dto;
    }
}
