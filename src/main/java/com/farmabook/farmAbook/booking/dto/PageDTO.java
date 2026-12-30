package com.farmabook.farmAbook.booking.dto;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/** One page of a longer list. */
public record PageDTO<T>(List<T> items, boolean hasMore) {

    public static <E, T> PageDTO<T> of(Page<E> page, Function<E, T> map) {
        return new PageDTO<>(page.getContent().stream().map(map).toList(), page.hasNext());
    }
}
