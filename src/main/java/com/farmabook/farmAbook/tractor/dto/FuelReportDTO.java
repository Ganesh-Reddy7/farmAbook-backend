package com.farmabook.farmAbook.tractor.dto;

import com.farmabook.farmAbook.tractor.enums.EquipmentType;
import com.farmabook.farmAbook.tractor.enums.FuelCheckKind;
import com.farmabook.farmAbook.tractor.enums.FuelUnit;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Diesel of one tractor, or of all, in a financial year.
 *
 * @param paidPerLitre  null without purchases
 * @param ownAverage    whether the rates follow from what this farmer bought; otherwise they are the usual ones
 * @param morePercent   how much more diesel the last two months needed for the same work; null when it is not clearly more
 * @param rates         one for work without equipment and one for each type of equipment
 * @param months        only months with diesel or work, the latest first
 * @param oddPurchases  purchases whose price per litre is far from the usual, the latest first
 * @param tanks         the diesel left in this tractor, or in each active one
 * @param checks        corrections the farmer made to it in the year, the latest first
 */
public record FuelReportDTO(
        DieselPriceDTO price, BigDecimal litres, BigDecimal cost, BigDecimal paidPerLitre,
        boolean ownAverage, Integer morePercent, List<Rate> rates, List<MonthTotal> months, List<Purchase> oddPurchases,
        List<Tank> tanks, List<Check> checks) {

    /** @param equipmentType null for work without equipment */
    public record Rate(EquipmentType equipmentType, BigDecimal litres, FuelUnit per) {
    }

    /** @param month its first day */
    public record MonthTotal(LocalDate month, BigDecimal litres, BigDecimal cost, BigDecimal acres, BigDecimal hours) {
    }

    /**
     * @param litresLeft estimated; null before any purchase or check
     * @param checkedOn  when the farmer last corrected it, or null
     */
    public record Tank(Long tractorId, String tractor, BigDecimal litresLeft, LocalDate checkedOn) {
    }

    /** @param difference to the estimate, negative when there was less; null without an estimate */
    public record Check(UUID id, String tractor, FuelCheckKind kind, BigDecimal litres, BigDecimal litresLeft,
                        BigDecimal difference, LocalDate date) {
    }

    public record Purchase(Long expenseId, LocalDate date, BigDecimal litres, BigDecimal cost, BigDecimal perLitre) {
    }
}
