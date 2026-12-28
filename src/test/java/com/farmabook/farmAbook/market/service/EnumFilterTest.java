package com.farmabook.farmAbook.market.service;

import com.farmabook.farmAbook.market.enums.SampleStatus;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EnumFilterTest {

    @Test
    void withoutAChoiceEveryStatusCounts() {
        assertThat(EnumFilter.orAll(null, SampleStatus.class)).containsExactly(SampleStatus.values());
        assertThat(EnumFilter.orAll(List.of(), SampleStatus.class)).containsExactly(SampleStatus.values());
    }

    @Test
    void keepsTheChoice() {
        assertThat(EnumFilter.orAll(List.of(SampleStatus.SENT), SampleStatus.class)).containsExactly(SampleStatus.SENT);
    }
}
