package com.farmabook.farmAbook.tractor.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DieselFeedTest {

    private DieselFeedClient.Feed parse(String json) throws Exception {
        return DieselFeedClient.parse(new ObjectMapper().readTree(json));
    }

    @Test
    void readsOnlyRowsThatAreClear() throws Exception {
        var feed = parse("""
                {"last_updated_ist": "2026-12-28T12:39:23.490619+05:30", "source": "x",
                 "petrol": [{"city": "Guntur", "state": "Andhra Pradesh", "price": 117.1}],
                 "diesel": [{"city": "Guntur", "state": "Andhra Pradesh", "price": 104.9},
                            {"city": "Chittoor", "state": null, "price": 106.06},
                            {"city": "Kurnool", "state": "Andhra Pradesh", "price": 1049},
                            {"city": "Prakasam", "state": "Andhra Pradesh", "price": null}]}""");
        assertThat(feed.date()).isEqualTo(LocalDate.of(2026, 12, 28));
        assertThat(feed.prices()).containsExactly(
                new DieselFeedClient.FeedPrice("Andhra Pradesh", "Guntur", new BigDecimal("104.9")));
    }

    @Test
    void refusesAnotherFile() {
        assertThatThrownBy(() -> parse("{\"message\": \"Not found\"}")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> parse("")).isInstanceOf(RuntimeException.class);
    }
}
