package com.farmabook.farmAbook.ai.enums;

import java.util.Arrays;
import java.util.List;

/** What a question is about. Described for the AI in resources/ai/topics.txt; keep both the same. */
public enum Topic {
    SUMMARY, PROFIT, SPENDING, EARNINGS, CROPS, UNPAID, LOANS_TAKEN, LOANS_GIVEN, SOWN, COMPARE,
    /** Work with the tractor, and what each piece of equipment earns. */
    TRACTOR, EQUIPMENT,
    /** Prices of the day at the mandi. */
    MANDI_PRICE,
    /** Own orders and offers in the E-Market. */
    MARKET,
    /** Everything open with one worker, lender or client. Only found by the name, never by the AI. */
    PERSON,
    /** Not in the records of the farmer. */
    OTHER;

    /** The topics the AI can choose from. */
    public static List<Topic> forAi() {
        return Arrays.stream(values()).filter(topic -> topic != PERSON).toList();
    }
}
