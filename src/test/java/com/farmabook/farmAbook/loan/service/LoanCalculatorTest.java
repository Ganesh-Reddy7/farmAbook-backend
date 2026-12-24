package com.farmabook.farmAbook.loan.service;

import com.farmabook.farmAbook.loan.entity.LoanPayment;
import com.farmabook.farmAbook.loan.entity.LoanTransaction;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Loans of 10,000 at 2% a month from 1 January 2025, unless stated otherwise. */
class LoanCalculatorTest {

    private final LoanCalculator calculator = new LoanCalculator();

    @Test
    void interestCountsFullMonthsAndThirtiethsForDays() {
        assertBalance(10000, 0, on("2025-01-01", loan(null)));
        assertBalance(10000, 200, on("2025-02-01", loan(null)));
        assertBalance(10000, 300, on("2025-02-16", loan(null)));
        assertBalance(10000, 0, on("2024-12-01", loan(null)));
    }

    @Test
    void interestIsChargedOnlyOnUnpaidPrincipal() {
        LoanCalculator.Balance balance = on("2025-03-01", loan(null), payment(5200, "2025-02-01"));

        assertBalance(5000, 100, balance);
        assertSplit(200, 5000, balance.payments().get(0));
    }

    @Test
    void unpaidInterestIsCarriedForward() {
        LoanCalculator.Balance balance = on("2025-07-01", loan(null), payment(100, "2025-06-01"));

        // 1,000 due after five months, 100 paid, then one more month
        assertBalance(10000, 1100, balance);
        assertSplit(100, 0, balance.payments().get(0));
    }

    @Test
    void unpaidInterestJoinsThePrincipalAtEveryMaturity() {
        LoanTransaction loan = loan(1);

        assertBalance(10000, 2393.33, on("2025-12-30", loan));
        assertBalance(12400, 0, on("2026-01-01", loan));
        LoanCalculator.Balance balance = on("2027-02-01", loan);
        assertBalance(15376, 307.52, balance);
        assertEquals(5376, balance.addedInterest());
        assertEquals(LocalDate.parse("2027-01-01"), balance.lastMaturityDate());
        assertEquals(LocalDate.parse("2028-01-01"), balance.nextMaturityDate());
    }

    @Test
    void interestAlreadyPaidIsNotTakenOffThePrincipalAtMaturity() {
        LoanCalculator.Balance balance = on("2026-01-01", loan(1), payment(1200, "2025-07-01"));

        assertBalance(11200, 0, balance);
        assertEquals(1200, balance.addedInterest());
    }

    @Test
    void paymentOnTheMaturityDateCountsBeforeInterestIsAdded() {
        LoanCalculator.Balance balance = on("2026-01-01", loan(1), payment(2400, "2026-01-01"));

        assertBalance(10000, 0, balance);
        assertEquals(0, balance.addedInterest());
    }

    @Test
    void paymentsCountFromTheirOwnDateInAnyOrder() {
        LoanCalculator.Balance balance = on("2025-04-01", loan(null),
                payment(5100, "2025-03-01"), payment(5200, "2025-02-01"));

        assertBalance(0, 0, balance);
        assertTrue(balance.paidOff());
        assertSplit(200, 5000, balance.payments().get(0));
        assertSplit(100, 5000, balance.payments().get(1));
    }

    @Test
    void moreThanIsDuePaysTheLoanOff() {
        LoanCalculator.Balance balance = on("2025-06-01", loan(null), payment(10201, "2025-02-01"));

        assertBalance(0, 0, balance);
        assertTrue(balance.paidOff());
        assertSplit(200, 10000, balance.payments().get(0));
    }

    @Test
    void monthEndAndLeapDayKeepTheirDate() {
        LoanTransaction loan = loan(1);
        loan.setStartDate(LocalDate.parse("2024-02-29"));

        assertEquals(LocalDate.parse("2028-02-29"), on("2027-03-01", loan).nextMaturityDate());

        loan = loan(null);
        loan.setStartDate(LocalDate.parse("2025-01-31"));
        assertBalance(10000, 200, on("2025-02-28", loan));
        assertBalance(10000, 400, on("2025-03-31", loan));
    }

    @Test
    void missingValuesOfOldRowsCountAsZero() {
        LoanTransaction loan = loan(0);
        loan.setInterestRate(null);
        LoanPayment undated = payment(100, "2025-01-01");
        undated.setPaymentDate(null);

        LoanCalculator.Balance balance = on("2025-06-01", loan, undated);

        assertBalance(9900, 0, balance);
        assertNull(balance.nextMaturityDate());
        assertFalse(balance.paidOff());
    }

    private LoanCalculator.Balance on(String date, LoanTransaction loan, LoanPayment... payments) {
        return calculator.balanceOn(LocalDate.parse(date), loan, List.of(payments));
    }

    private void assertBalance(double principal, double interest, LoanCalculator.Balance balance) {
        assertEquals(principal, balance.principal(), "principal");
        assertEquals(interest, balance.interest(), "interest");
    }

    private void assertSplit(double interest, double principal, LoanCalculator.PaymentSplit split) {
        assertEquals(interest, split.interestPaid(), "interest paid");
        assertEquals(principal, split.principalPaid(), "principal paid");
    }

    private LoanTransaction loan(Integer maturityYears) {
        LoanTransaction loan = new LoanTransaction();
        loan.setPrincipal(10000.0);
        loan.setInterestRate(2.0);
        loan.setStartDate(LocalDate.parse("2025-01-01"));
        loan.setMaturityPeriodYears(maturityYears);
        return loan;
    }

    private LoanPayment payment(double amount, String date) {
        LoanPayment payment = new LoanPayment();
        payment.setAmount(amount);
        payment.setPaymentDate(LocalDate.parse(date));
        return payment;
    }
}
