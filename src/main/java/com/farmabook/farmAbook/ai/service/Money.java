package com.farmabook.farmAbook.ai.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.function.Function;

/** Some modules keep amounts as doubles, answers always have two decimals. */
final class Money {

    private Money() {
    }

    static BigDecimal of(Double value) {
        return BigDecimal.valueOf(value != null ? value : 0).setScale(2, RoundingMode.HALF_UP);
    }

    static <T> BigDecimal sum(Collection<T> list, Function<T, Double> value) {
        return add(list, item -> of(value.apply(item)));
    }

    static <T> BigDecimal add(Collection<T> list, Function<T, BigDecimal> value) {
        return list.stream().map(value).filter(v -> v != null).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }
}
