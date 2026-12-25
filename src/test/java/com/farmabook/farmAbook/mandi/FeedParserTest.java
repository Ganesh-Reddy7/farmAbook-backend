package com.farmabook.farmAbook.mandi;

import com.farmabook.farmAbook.mandi.service.FeedParser;
import com.farmabook.farmAbook.mandi.service.FeedPrice;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class FeedParserTest {

    private Optional<FeedPrice> parse(String prices) throws Exception {
        return new FeedParser().parse(new ObjectMapper().readTree("""
                {"state":"Telangana","district":"Warangal","market":" Warangal  APMC ","commodity":"Cotton",
                 "variety":"Other","grade":"FAQ","arrival_date":"24/12/2026",%s}""".formatted(prices)));
    }

    @Test
    void readsTextAndNumbers() throws Exception {
        FeedPrice price = parse("\"min_price\":\"6,000\",\"max_price\":7200.5,\"modal_price\":\"7000\"").orElseThrow();
        assertThat(price.market()).isEqualTo("Warangal APMC");
        assertThat(price.date()).isEqualTo(LocalDate.of(2026, 12, 24));
        assertThat(price.low()).isEqualByComparingTo("6000");
        assertThat(price.high()).isEqualByComparingTo("7200.5");
    }

    @Test
    void repairsMissingAndMixedUpPrices() throws Exception {
        FeedPrice only = parse("\"min_price\":\"NA\",\"max_price\":\"0\",\"modal_price\":\"7000\"").orElseThrow();
        assertThat(only.low()).isEqualByComparingTo("7000");
        assertThat(only.high()).isEqualByComparingTo("7000");
        FeedPrice mixed = parse("\"min_price\":\"8000\",\"max_price\":\"6000\",\"modal_price\":\"7000\"").orElseThrow();
        assertThat(mixed.low()).isEqualByComparingTo("6000");
        assertThat(mixed.high()).isEqualByComparingTo("8000");
    }

    @Test
    void leavesOutRowsWithoutAPrice() throws Exception {
        assertThat(parse("\"min_price\":\"1\",\"max_price\":\"2\",\"modal_price\":\"0\"")).isEmpty();
        assertThat(parse("\"min_price\":0.01,\"max_price\":0.01,\"modal_price\":0.01")).as("filled in only").isEmpty();
        assertThat(parse("\"min_price\":\"x\",\"max_price\":\"2\",\"modal_price\":\"5\"")).isEmpty();
    }
}
