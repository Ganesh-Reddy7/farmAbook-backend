package com.farmabook.farmAbook.market.service;

import com.farmabook.farmAbook.common.exception.BusinessRuleException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FullAddressTest {

    @Test
    void takesHouseStreetAndPincode() {
        assertThat(FullAddress.require(" 12-4, Market Road\nMallapur - 504001 ")).isEqualTo("12-4, Market Road\nMallapur - 504001");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "Guntur", "504001", "Guntur - 504001", "12 Market Road, Mallapur",
            "12 Market Road, Mallapur - 004001", "12 Market Road, Mallapur - 5040011"})
    void refusesWhatNobodyCouldFind(String address) {
        assertThatThrownBy(() -> FullAddress.require(address)).isInstanceOf(BusinessRuleException.class);
    }
}
