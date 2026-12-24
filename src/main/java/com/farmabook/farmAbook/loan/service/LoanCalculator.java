package com.farmabook.farmAbook.loan.service;

import com.farmabook.farmAbook.loan.entity.LoanPayment;
import com.farmabook.farmAbook.loan.entity.LoanTransaction;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Works out what is due on a loan from its start date, rate and payments:
 * <ol>
 *   <li>Interest is charged only on the principal that is still unpaid.</li>
 *   <li>A payment covers interest first; unpaid interest is carried forward.</li>
 *   <li>On each maturity date, unpaid interest is added to the principal.</li>
 *   <li>A payment counts from its own date. On a maturity date it counts first.</li>
 * </ol>
 * Interest is a percentage per month; days beyond full months count as 1/30 month.
 */
@Component
public class LoanCalculator {

    /** How one payment was divided. */
    public record PaymentSplit(LoanPayment payment, double interestPaid, double principalPaid) {
    }

    /**
     * @param principal             principal still unpaid, with any interest added at maturity
     * @param interest              unpaid interest that is not part of the principal
     * @param addedInterest         all interest that was added to the principal at maturity dates
     * @param lastMaturityDate      last date interest was added, or the start date
     * @param nextMaturityDate      null when the loan has no maturity period
     * @param paidOff               true when a payment cleared everything that was due
     */
    public record Balance(double principal, double interest, double addedInterest,
                          LocalDate lastMaturityDate, LocalDate nextMaturityDate,
                          boolean paidOff, List<PaymentSplit> payments) {
    }

    public Balance balanceOn(LocalDate date, LoanTransaction loan, List<LoanPayment> payments) {
        LocalDate start = loan.getStartDate() != null ? loan.getStartDate() : date;
        double rate = orZero(loan.getInterestRate());
        Integer years = loan.getMaturityPeriodYears();
        boolean matures = years != null && years > 0;

        double principal = orZero(loan.getPrincipal());
        double interest = 0;
        double addedInterest = 0;
        boolean paidOff = false;
        LocalDate countedUntil = start;
        LocalDate lastMaturity = start;
        int periods = 1;
        LocalDate nextMaturity = matures ? start.plusYears(years) : null;
        List<PaymentSplit> splits = new ArrayList<>();

        List<LoanPayment> inOrder = payments.stream()
                .sorted(Comparator.comparing((LoanPayment p) -> dateOf(p, start))
                        .thenComparing(LoanPayment::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        // One extra round after the last payment brings the balance up to the requested date
        for (int i = 0; i <= inOrder.size(); i++) {
            LoanPayment payment = i < inOrder.size() ? inOrder.get(i) : null;
            LocalDate until = payment != null ? dateOf(payment, start) : date;

            while (nextMaturity != null
                    && (payment != null ? nextMaturity.isBefore(until) : !nextMaturity.isAfter(until))) {
                interest = round(interest + interestFor(principal, rate, countedUntil, nextMaturity));
                principal = round(principal + interest);
                addedInterest = round(addedInterest + interest);
                interest = 0;
                countedUntil = nextMaturity;
                lastMaturity = nextMaturity;
                periods++;
                // Counted from the start, so that 29 February does not turn into the 28th for good
                nextMaturity = start.plusYears((long) years * periods);
            }
            interest = round(interest + interestFor(principal, rate, countedUntil, until));
            if (until.isAfter(countedUntil)) {
                countedUntil = until;
            }

            if (payment != null) {
                double amount = orZero(payment.getAmount());
                double interestPaid = Math.min(amount, interest);
                double principalPaid = round(Math.min(amount - interestPaid, principal));
                interest = round(interest - interestPaid);
                principal = round(principal - principalPaid);
                splits.add(new PaymentSplit(payment, interestPaid, principalPaid));
                paidOff = principal == 0 && interest == 0;
            }
        }
        return new Balance(principal, interest, addedInterest, lastMaturity, nextMaturity, paidOff, splits);
    }

    private double interestFor(double principal, double monthlyRatePercent, LocalDate from, LocalDate to) {
        if (!to.isAfter(from)) {
            return 0;
        }
        int months = 0;
        while (!from.plusMonths(months + 1L).isAfter(to)) {
            months++;
        }
        long days = ChronoUnit.DAYS.between(from.plusMonths(months), to);
        return principal * monthlyRatePercent / 100 * (months + days / 30.0);
    }

    // Older payments may lack a date or, by mistake, be dated before the loan
    private LocalDate dateOf(LoanPayment payment, LocalDate start) {
        LocalDate date = payment.getPaymentDate();
        return date == null || date.isBefore(start) ? start : date;
    }

    private double orZero(Double value) {
        return value == null ? 0 : value;
    }

    private double round(double value) {
        return Math.round(value * 100) / 100.0;
    }
}
