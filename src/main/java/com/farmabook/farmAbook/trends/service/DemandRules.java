package com.farmabook.farmAbook.trends.service;

import com.farmabook.farmAbook.trends.enums.DemandLevel;
import com.farmabook.farmAbook.trends.enums.DemandReason;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * How well a crop sells, from fixed rules. It is a hint and no advice what to sow: a price also rises after a bad
 * harvest, and how much is sold is not known.
 */
public final class DemandRules {

    /** Percent a price has to move to count. */
    static final double PRICE_MOVED = 5;
    /** So much of the support price is clearly above it. */
    static final double ABOVE_MSP = 1.1;
    /** A share of the area has to grow or shrink by so many points and by a quarter. */
    static final double SHARE_MOVED = 3;
    static final double SHARE_FACTOR = 1.25;

    public record Demand(DemandLevel level, List<DemandReason> reasons) {
    }

    private DemandRules() {
    }

    /**
     * @param price  rupees per quintal, or null
     * @param change of the price in percent, or null
     * @param msp    the support price, or null
     * @param share  of the sown area in percent
     * @param before the share a year before, or null
     */
    public static Demand of(BigDecimal price, BigDecimal change, BigDecimal msp, BigDecimal share, BigDecimal before) {
        List<DemandReason> reasons = new ArrayList<>();
        int points = 0;
        if (price != null && change != null) {
            boolean up = change.doubleValue() >= PRICE_MOVED;
            boolean down = change.doubleValue() <= -PRICE_MOVED;
            reasons.add(up ? DemandReason.PRICE_UP : down ? DemandReason.PRICE_DOWN : DemandReason.PRICE_SAME);
            points += up ? 1 : down ? -1 : 0;
        }
        if (price != null && msp != null) {
            boolean below = price.compareTo(msp) < 0;
            boolean above = price.doubleValue() >= msp.doubleValue() * ABOVE_MSP;
            reasons.add(below ? DemandReason.BELOW_MSP : above ? DemandReason.ABOVE_MSP : DemandReason.NEAR_MSP);
            points += below ? -1 : above ? 1 : 0;
        }
        boolean known = !reasons.isEmpty();
        if (share != null && before != null) {
            double now = share.doubleValue();
            double then = before.doubleValue();
            if (now - then >= SHARE_MOVED && now >= then * SHARE_FACTOR) {
                reasons.add(DemandReason.MORE_SOWN);
                points--;
            } else if (then - now >= SHARE_MOVED && then >= now * SHARE_FACTOR) {
                reasons.add(DemandReason.LESS_SOWN);
                points++;
            }
        }
        DemandLevel level = !known ? DemandLevel.UNKNOWN
                : points > 0 ? DemandLevel.HIGH : points < 0 ? DemandLevel.LOW : DemandLevel.STEADY;
        return new Demand(level, List.copyOf(reasons));
    }
}
