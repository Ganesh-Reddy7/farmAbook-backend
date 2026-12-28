package com.farmabook.farmAbook.tractor.service;

import com.farmabook.farmAbook.tractor.entity.TractorActivity;
import com.farmabook.farmAbook.tractor.entity.TractorExpense;
import com.farmabook.farmAbook.tractor.entity.TractorFuelCheck;
import com.farmabook.farmAbook.tractor.enums.EquipmentType;
import com.farmabook.farmAbook.tractor.enums.FuelCheckKind;
import com.farmabook.farmAbook.tractor.enums.FuelUnit;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.OptionalDouble;
import java.util.TreeMap;

/** Estimates diesel from the work, and compares it with what was really bought. */
final class FuelMath {

    static final double LITRES_PER_ACRE = 3;

    /** Longer than this the end was probably forgotten or mistyped. */
    private static final double LONGEST_JOB_HOURS = 16;
    private static final double ENOUGH_LITRES = 60;
    private static final int ENOUGH_PURCHASES = 3;

    private FuelMath() {
    }

    static boolean isFuel(TractorExpense e) {
        return "fuel".equalsIgnoreCase(e.getType()) && e.getLitres() != null && e.getLitres() > 0
                && e.getExpenseDate() != null;
    }

    /** Hours worked, also past midnight. 0 when unknown. */
    static double hours(TractorActivity a) {
        if (a.getStartTime() == null || a.getEndTime() == null) return 0;
        double hours = Duration.between(a.getStartTime(), a.getEndTime()).toMinutes() / 60.0;
        if (hours < 0) hours += 24;
        return hours > LONGEST_JOB_HOURS ? 0 : hours;
    }

    /** What the work usually needs. */
    static double usualLitres(TractorActivity a) {
        EquipmentType type = a.getEquipment() == null ? null : a.getEquipment().getType();
        double acres = a.getAcresWorked() == null ? 0 : a.getAcresWorked();
        if (type == null) return acres * LITRES_PER_ACRE;
        return type.getFuelLitres().doubleValue() * (type.getFuelUnit() == FuelUnit.ACRE ? acres : hours(a));
    }

    /**
     * How much diesel the tractor really needs, compared with the usual: 1.2 is a fifth more. Farmers buy diesel for
     * the money at hand and seldom fill the tank, so single purchases say little. Over several of them what is left in
     * the tank hardly matters: what was bought from the first day up to the last was used by the work in between.
     * Empty without enough purchases and work, or when the two do not fit together because entries are missing.
     */
    static OptionalDouble factor(List<TractorExpense> expenses, List<TractorActivity> work,
                                 List<TractorFuelCheck> checks, LocalDate from, LocalDate to) {
        List<TractorExpense> bought = expenses.stream()
                .filter(e -> isFuel(e) && !e.getExpenseDate().isBefore(from) && !e.getExpenseDate().isAfter(to)).toList();
        List<LocalDate> days = bought.stream().map(TractorExpense::getExpenseDate).distinct().sorted().toList();
        if (days.size() < ENOUGH_PURCHASES) return OptionalDouble.empty();
        LocalDate first = days.get(0);
        LocalDate last = days.get(days.size() - 1); // not used up yet
        double litres = bought.stream().filter(e -> e.getExpenseDate().isBefore(last))
                .mapToDouble(TractorExpense::getLitres).sum();
        // The work did not need what was lost
        litres -= checks.stream().filter(c -> c.getKind() == FuelCheckKind.LOST)
                .filter(c -> !dayOf(c).isBefore(first) && dayOf(c).isBefore(last))
                .mapToDouble(c -> c.getLitres().doubleValue()).sum();
        double usual = work.stream()
                .filter(a -> !a.getActivityDate().isBefore(first) && a.getActivityDate().isBefore(last))
                .mapToDouble(FuelMath::usualLitres).sum();
        if (usual < ENOUGH_LITRES) return OptionalDouble.empty();
        double factor = litres / usual;
        return factor < 0.5 || factor > 2 ? OptionalDouble.empty() : OptionalDouble.of(factor);
    }

    static LocalDate dayOf(TractorFuelCheck check) {
        return check.getCreatedAt().toLocalDate();
    }

    /**
     * Diesel left in the tank of one tractor: what the farmer found at the last check, or nothing before the first
     * purchase, plus what was bought and less what the work used since. A job uses the noted litres, else the
     * estimate. The tank is never below empty: then an estimate was too high or a purchase is missing.
     *
     * @param last the latest check, or null
     * @return empty before any purchase or check
     */
    static OptionalDouble left(List<TractorExpense> expenses, List<TractorActivity> work, TractorFuelCheck last,
                               double factor) {
        List<TractorExpense> bought = expenses.stream().filter(FuelMath::isFuel)
                .filter(e -> last == null || isAfter(last, e.getExpenseDate(), e.getId(), last.getLastExpenseId())).toList();
        LocalDate start = last != null ? dayOf(last)
                : bought.stream().map(TractorExpense::getExpenseDate).min(LocalDate::compareTo).orElse(null);
        if (start == null) return OptionalDouble.empty();
        TreeMap<LocalDate, double[]> days = new TreeMap<>(); // bought, used
        bought.forEach(e -> days.computeIfAbsent(e.getExpenseDate(), d -> new double[2])[0] += e.getLitres());
        work.stream()
                .filter(a -> last == null ? !a.getActivityDate().isBefore(start)
                        : isAfter(last, a.getActivityDate(), a.getId(), last.getLastActivityId()))
                .forEach(a -> days.computeIfAbsent(a.getActivityDate(), d -> new double[2])[1] +=
                        a.getFuelLitres() != null ? a.getFuelLitres().doubleValue() : usualLitres(a) * factor);
        double left = last == null ? 0 : last.getLitresLeft().doubleValue();
        for (double[] day : days.values()) {
            left = Math.max(left + day[0] - day[1], 0);
        }
        return OptionalDouble.of(left);
    }

    /** Entered after the check, and not for a day before it: the farmer saw the result of that in the tank. */
    private static boolean isAfter(TractorFuelCheck check, LocalDate day, long id, long lastId) {
        return id > lastId && !day.isBefore(dayOf(check));
    }
}
