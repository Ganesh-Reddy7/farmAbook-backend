package com.farmabook.farmAbook.tractor.service;

import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.tractor.dto.MonthlyStatsDTO;
import com.farmabook.farmAbook.tractor.entity.TractorActivity;
import com.farmabook.farmAbook.tractor.entity.TractorExpense;
import com.farmabook.farmAbook.tractor.entity.Tractor;
import com.farmabook.farmAbook.tractor.enums.PaymentStatus;
import com.farmabook.farmAbook.tractor.repository.TractorActivityRepository;
import com.farmabook.farmAbook.tractor.repository.TractorClientRepository;
import com.farmabook.farmAbook.tractor.repository.TractorExpenseRepository;
import com.farmabook.farmAbook.tractor.repository.TractorRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The tractor year runs April to March, and payments cannot exceed the balance. */
@ExtendWith(MockitoExtension.class)
class TractorYearAndPaymentTest {

    private static final UUID USER = UUID.randomUUID();
    private static final LocalDate START = LocalDate.of(2026, 4, 1);
    private static final LocalDate END = LocalDate.of(2027, 3, 31);

    @Mock private TractorRepository tractors;
    @Mock private TractorActivityRepository activities;
    @Mock private TractorExpenseRepository expenses;
    @Mock private TractorClientRepository clients;
    @Mock private FarmerAccessService access;
    @Mock private TractorEquipmentService equipment;

    @Mock private TractorFuelService fuel;
    private TractorService tractorService;
    private TractorActivityService activityService;
    private TractorExpenseService expenseService;
    private final Farmer farmer = new Farmer();
    private final Tractor tractor = new Tractor();

    @BeforeEach
    void setUp() {
        tractorService = new TractorService(tractors, expenses, activities, access);
        activityService = new TractorActivityService(activities, tractors, access, clients, equipment, fuel, org.mockito.Mockito.mock(BookingJobs.class),
                org.mockito.Mockito.mock(MachineOfferService.class));
        expenseService = new TractorExpenseService(expenses, tractors, access, equipment);
        farmer.setId(1L);
        tractor.setId(10L);
        tractor.setFarmer(farmer);
    }

    @Test
    void monthlyStatsStartInAprilAndUseOnlyTheChosenTractor() {
        when(activities.findByFarmerIdAndTractorIdAndActivityDateBetween(1L, 10L, START, END))
                .thenReturn(List.of(activity(9000, 0, LocalDate.of(2027, 1, 5))));
        when(expenses.findByFarmerIdAndTractorIdAndExpenseDateBetween(1L, 10L, START, END))
                .thenReturn(List.of(expense(500, LocalDate.of(2026, 4, 2))));

        List<MonthlyStatsDTO> months = tractorService.getMonthlyStats(USER, 1L, 2026, 10L).getMonthlyData();

        assertEquals(List.of("Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec", "Jan", "Feb", "Mar"),
                months.stream().map(MonthlyStatsDTO::getMonth).toList());
        assertEquals(500, months.get(0).getExpenseAmount());
        assertEquals(9000, months.get(9).getReturnsAmount());
    }

    @Test
    void yearlyFiguresCoverAprilToMarch() {
        when(activities.findByFarmerIdAndActivityDateBetween(1L, START, END))
                .thenReturn(List.of(activity(9000, 4000, LocalDate.of(2027, 3, 31))));
        when(expenses.findByFarmerIdAndExpenseDateBetween(1L, START, END))
                .thenReturn(List.of(expense(500, START)));

        var stats = tractorService.getYearlyStats(USER, 1L, 2026, 2026).getYearlyData().get(0);
        assertEquals(9000, stats.getTotalReturns());
        assertEquals(500, stats.getTotalExpenses());

        var returns = activityService.getActivityTrendRange(USER, 1L, 2026, 2026).getYearlyData().get(0);
        assertEquals("Apr", returns.getMonthlyActivities().get(0).getMonth());
        assertEquals(9000, returns.getMonthlyActivities().get(11).getTotal());
        assertEquals(5000, returns.getTotalYearRemaining());

        var spent = expenseService.getExpenseTrendRange(USER, 1L, 2026, 2026).getYearlyData().get(0);
        assertEquals("APR", spent.getMonthlyExpenses().get(0).getMonth());
        assertEquals(500, spent.getMonthlyExpenses().get(0).getTotal());

        assertEquals(1, activityService.getActivitiesByFarmer(USER, 1L, 2026, null).getActivities().size());
        assertEquals(1, expenseService.getExpensesByFilter(USER, 1L, 2026, null).size());
    }

    @Test
    void aSingleMonthKeepsItsCalendarYear() {
        activityService.getActivitiesByFarmer(USER, 1L, 2027, 1);
        expenseService.getExpensesByFilter(USER, 1L, 2027, 1);
        verify(activities).findActivitiesFlexible(1L, 2027, 1);
        verify(expenses).findExpensesFlexible(1L, 2027, 1);
    }

    @ParameterizedTest
    @ValueSource(doubles = {0, -50, 5001, Double.NaN})
    void wrongPaymentsAreRefused(double amount) {
        when(activities.findById(5L)).thenReturn(Optional.of(activity(9000, 4000, START)));
        assertThrows(IllegalArgumentException.class, () -> activityService.addPayment(USER, 5L, amount));
        verify(activities, never()).save(any());
    }

    @Test
    void payingTheBalanceClosesTheActivity() {
        when(activities.findById(5L)).thenReturn(Optional.of(activity(9000, 4000, START)));
        when(activities.save(any())).thenAnswer(i -> i.getArgument(0));
        TractorActivity paid = activityService.addPayment(USER, 5L, 5000.0);
        assertEquals(PaymentStatus.PAID, paid.getPaymentStatus());
        assertEquals(0, paid.getAmountRemaining());
    }

    private TractorActivity activity(double earned, double paid, LocalDate date) {
        TractorActivity activity = new TractorActivity();
        activity.setFarmer(farmer);
        activity.setTractor(tractor);
        activity.setActivityDate(date);
        activity.setAmountEarned(earned);
        activity.setAmountPaid(paid);
        activity.recalculateAmounts();
        return activity;
    }

    private TractorExpense expense(double cost, LocalDate date) {
        TractorExpense expense = new TractorExpense();
        expense.setFarmer(farmer);
        expense.setTractor(tractor);
        expense.setExpenseDate(date);
        expense.setType("Fuel");
        expense.setCost(cost);
        return expense;
    }
}
