package com.farmabook.farmAbook.market.service;

import java.util.List;

/** An optional filter of a list by its status. */
final class EnumFilter {

    private EnumFilter() {
    }

    /** What the user chose, or every value when nothing was chosen. */
    static <E extends Enum<E>> List<E> orAll(List<E> chosen, Class<E> type) {
        return chosen == null || chosen.isEmpty() ? List.of(type.getEnumConstants()) : chosen;
    }
}
