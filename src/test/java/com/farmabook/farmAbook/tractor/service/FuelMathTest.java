package com.farmabook.farmAbook.tractor.service;

import com.farmabook.farmAbook.tractor.entity.TractorActivity;
import com.farmabook.farmAbook.tractor.entity.TractorEquipment;
import com.farmabook.farmAbook.tractor.entity.TractorExpense;
import com.farmabook.farmAbook.tractor.entity.TractorFuelCheck;
import com.farmabook.farmAbook.tractor.enums.EquipmentType;
import com.farmabook.farmAbook.tractor.enums.FuelCheckKind;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class FuelMathTest {

    private static final LocalDate START = LocalDate.of(2026, 6, 1);

    private final List<TractorExpense> bought = new ArrayList<>();
    private final List<TractorActivity> work = new ArrayList<>();
    private final List<TractorFuelCheck> checks = new ArrayList<>();

    private void buy(int day, double litres) {
        TractorExpense e = new TractorExpense();
        e.setId(bought.size() + 1L);
        e.setType("Fuel");
        e.setExpenseDate(START.plusDays(day));
        e.setLitres(litres);
        bought.add(e);
    }

    private TractorActivity work(int day, EquipmentType type, double acres, String from, String to) {
        TractorActivity a = new TractorActivity();
        a.setActivityDate(START.plusDays(day));
        a.setId(work.size() + 1L);
        a.setAcresWorked(acres);
        if (from != null) {
            a.setStartTime(LocalTime.parse(from));
            a.setEndTime(LocalTime.parse(to));
        }
        if (type != null) {
            TractorEquipment tool = new TractorEquipment();
            tool.setType(type);
            a.setEquipment(tool);
        }
        work.add(a);
        return a;
    }

    private OptionalDouble factor() {
        return FuelMath.factor(bought, work, checks, START, START.plusDays(100));
    }

    @Test
    void fieldWorkGoesByTheAcreAndATrailerByTheHour() {
        assertThat(FuelMath.usualLitres(work(0, null, 2, "09:00", "10:00"))).isEqualTo(6);
        assertThat(FuelMath.usualLitres(work(0, EquipmentType.ROTAVATOR, 2, "09:00", "10:00"))).isEqualTo(6);
        assertThat(FuelMath.usualLitres(work(0, EquipmentType.TRAILER, 5, "09:00", "11:30"))).isEqualTo(7.5);
        assertThat(FuelMath.usualLitres(work(0, EquipmentType.LEVELLER, 5, null, null))).isZero();
    }

    @Test
    void hoursGoPastMidnightButNotForDays() {
        assertThat(FuelMath.hours(work(0, null, 1, "22:00", "01:30"))).isEqualTo(3.5);
        assertThat(FuelMath.hours(work(0, null, 1, "08:00", "07:00"))).as("23 hours").isZero();
    }

    @Test
    void learnsFromSmallPurchasesWithoutTheLastOne() {
        buy(0, 20);
        buy(10, 40);
        buy(20, 12);
        buy(30, 500); // still in the tank
        work(5, null, 10, null, null);
        work(25, null, 10, null, null);
        work(30, null, 50, null, null); // from the last purchase on
        assertThat(factor().getAsDouble()).isCloseTo(1.2, within(0.001)); // 72 litres for 60
    }

    @Test
    void whatWasLostIsNotUsedByTheWork() {
        buy(0, 60);
        buy(10, 30);
        buy(30, 10);
        work(5, null, 25, null, null);
        check(6, FuelCheckKind.LOST, 15, 0);
        assertThat(factor().getAsDouble()).isCloseTo(1, within(0.001));
    }

    private TractorFuelCheck check(int day, FuelCheckKind kind, double litres, double left) {
        TractorFuelCheck c = new TractorFuelCheck();
        c.setKind(kind);
        c.setLitres(BigDecimal.valueOf(litres));
        c.setLitresLeft(BigDecimal.valueOf(left));
        c.setLastExpenseId(bought.size());
        c.setLastActivityId(work.size());
        c.setCreatedAt(START.plusDays(day).atTime(12, 0));
        checks.add(c);
        return c;
    }

    @Test
    void theTankHoldsWhatWasBoughtLessWhatWasUsed() {
        assertThat(FuelMath.left(bought, work, null, 1)).isEmpty();
        work(0, null, 100, null, null); // before the first purchase
        buy(1, 20);
        work(1, null, 4, null, null); // 12 litres
        assertThat(FuelMath.left(bought, work, null, 1)).hasValue(8);
        work(2, null, 1, null, null).setFuelLitres(new BigDecimal("2.5"));
        assertThat(FuelMath.left(bought, work, null, 1)).as("noted litres count").hasValue(5.5);
        work(3, null, 10, null, null);
        buy(4, 10);
        assertThat(FuelMath.left(bought, work, null, 1)).as("never below empty").hasValue(10);
    }

    @Test
    void goesOnFromTheLastCheck() {
        buy(1, 20);
        work(5, null, 1, null, null);
        TractorFuelCheck check = check(5, FuelCheckKind.LEFT, 9, 9);
        assertThat(FuelMath.left(bought, work, check, 1)).hasValue(9);
        work(5, null, 1, null, null); // later on the same day
        work(4, null, 1, null, null); // done before the check, entered after it
        buy(6, 5);
        assertThat(FuelMath.left(bought, work, check, 1)).hasValue(11);
    }

    @Test
    void doesNotLearnFromTooLittleOrFromMissingEntries() {
        buy(0, 60);
        buy(30, 60);
        work(5, null, 30, null, null);
        assertThat(factor()).as("two purchases").isEmpty();
        buy(15, 30);
        assertThat(factor()).isPresent();
        work.clear();
        work(5, null, 10, null, null);
        assertThat(factor()).as("little work").isEmpty();
        work.clear();
        work(5, null, 100, null, null);
        assertThat(factor()).as("diesel for a third of the work").isEmpty();
    }
}
