package com.farmabook.farmAbook.loan.service;

import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.loan.dto.LoanPaymentDTO;
import com.farmabook.farmAbook.loan.dto.LoanTransactionDTO;
import com.farmabook.farmAbook.loan.entity.LoanPayment;
import com.farmabook.farmAbook.loan.entity.LoanTransaction;
import com.farmabook.farmAbook.loan.repository.LoanPaymentRepository;
import com.farmabook.farmAbook.loan.repository.LoanRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** Loan 10: 10,000 at 2% a month, started 15 days ago, so 100 interest is due. */
@ExtendWith(MockitoExtension.class)
class LoanServiceTest {

    private static final UUID USER = UUID.randomUUID();

    private final LocalDate today = LocalDate.now();

    @Mock private LoanRepository loanRepository;
    @Mock private LoanPaymentRepository loanPaymentRepository;
    @Mock private FarmerAccessService farmerAccessService;
    @Spy private LoanCalculator loanCalculator;
    @InjectMocks private LoanService service;

    private final LoanTransaction loan = new LoanTransaction();
    private final List<LoanPayment> payments = new ArrayList<>();

    @BeforeEach
    void setUp() {
        Farmer farmer = new Farmer();
        farmer.setId(1L);
        loan.setId(10L);
        loan.setFarmer(farmer);
        loan.setPrincipal(10000.0);
        loan.setUpdatedPrincipal(10000.0);
        loan.setRemainingPrincipal(10000.0);
        loan.setInterestRate(2.0);
        loan.setStartDate(today.minusDays(15));
        lenient().when(loanRepository.findById(10L)).thenReturn(Optional.of(loan));
        lenient().when(loanRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        lenient().when(loanRepository.findByFarmerId(1L)).thenReturn(List.of(loan));
        lenient().when(loanPaymentRepository.findByLoanId(10L)).thenAnswer(i -> List.copyOf(payments));
        lenient().when(loanPaymentRepository.findByLoan_Farmer_Id(1L)).thenAnswer(i -> List.copyOf(payments));
        lenient().when(loanPaymentRepository.saveAll(any())).thenAnswer(i -> {
            payments.clear();
            i.<Iterable<LoanPayment>>getArgument(0).forEach(payments::add);
            return payments;
        });
    }

    @Test
    void paymentIsSavedWithTheChosenDateAndDivided() {
        LoanTransactionDTO after = service.makePayment(USER, payment(5050, today));

        assertEquals(today, payments.get(0).getPaymentDate());
        assertEquals(100, payments.get(0).getInterestPaid());
        assertEquals(4950, payments.get(0).getPrincipalPaid());
        assertEquals(5050, after.getRemainingPrincipal());
        assertEquals(0, after.getCurrentInterest());
        assertEquals(5050, after.getAmountPaid());
        assertFalse(after.getIsClosed());
    }

    @Test
    void earlierDatedPaymentLowersTheInterestAndRedividesLaterOnes() {
        service.makePayment(USER, payment(100, today));
        LoanTransactionDTO after = service.makePayment(USER, payment(5000, today.minusDays(15)));

        // Interest was charged on 5,000 only: 50 instead of 100
        assertEquals(4950, after.getRemainingPrincipal());
        assertEquals(50, payments.get(0).getInterestPaid());
        assertEquals(50, payments.get(0).getPrincipalPaid());
        List<LoanPaymentDTO> listed = service.getPaymentsByLoanId(USER, 10L);
        assertEquals(List.of(5000.0, 100.0), listed.stream().map(LoanPaymentDTO::getAmount).toList());
    }

    @Test
    void payingEverythingClosesTheLoan() {
        LoanTransactionDTO after = service.makePayment(USER, payment(10100, today));

        assertTrue(after.getIsClosed());
        assertEquals(today, after.getEndDate());
        assertEquals(0, after.getRemainingPrincipal());
        assertThrows(IllegalStateException.class, () -> service.makePayment(USER, payment(1, today)));
    }

    @Test
    void invalidPaymentsAreRejected() {
        for (LoanPaymentDTO invalid : List.of(
                payment(0, today),
                payment(10, today.plusDays(2)),
                payment(10, today.minusDays(16)))) {
            assertThrows(IllegalArgumentException.class, () -> service.makePayment(USER, invalid));
        }
        verify(loanPaymentRepository, never()).saveAll(any());
    }

    @Test
    void listShowsMaturedInterestWithoutAnyPaymentOrChange() {
        loan.setStartDate(today.minusYears(1));
        loan.setMaturityPeriodYears(1);
        loan.setNextMaturityDate(today);

        LoanTransactionDTO dto = service.getLoansByFarmer(USER, 1L).get(0);

        assertEquals(12400, dto.getRemainingPrincipal());
        assertEquals(12400, dto.getUpdatedPrincipal());
        assertEquals(0, dto.getCurrentInterest());
        assertEquals(today.minusYears(1).plusYears(2), dto.getNextMaturityDate());
        assertFalse(dto.getNearMaturity());
        verify(loanRepository, never()).save(any());
    }

    @Test
    void closedLoanEarnsNoMoreInterest() {
        LoanTransactionDTO closed = service.closeLoan(USER, 10L);
        assertEquals(100, closed.getFinalInterest());
        assertEquals(0, closed.getRemainingPrincipal());

        loan.setEndDate(today.minusDays(10));
        assertEquals(0, service.getLoansByFarmer(USER, 1L).get(0).getCurrentInterest());
        assertEquals(0, service.calculateCurrentInterest(USER, 10L));
    }

    private LoanPaymentDTO payment(double amount, LocalDate date) {
        LoanPaymentDTO dto = new LoanPaymentDTO();
        dto.setId(10L);
        dto.setAmount(amount);
        dto.setPaymentDate(date);
        return dto;
    }
}
