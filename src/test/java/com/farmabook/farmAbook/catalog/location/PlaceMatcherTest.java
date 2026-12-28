package com.farmabook.farmAbook.catalog.location;

import com.farmabook.farmAbook.catalog.location.service.PlaceMatcher;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PlaceMatcherTest {

    private final UUID id = UUID.randomUUID();

    @ParameterizedTest
    @CsvSource({"Chattisgarh,Chhattisgarh", "NCT of Delhi,Delhi", "Keralam,Kerala", "Jammu and Kashmir,Jammu And Kashmir",
            "Uttrakhand,Uttarakhand", "Andaman and Nicobar,Andaman And Nicobar Islands"})
    void findsStatesByTheNamesOfTheFeed(String feed, String ours) {
        assertThat(PlaceMatcher.findState(feed, Map.of(PlaceMatcher.normalize(ours), id))).contains(id);
    }

    @ParameterizedTest
    @CsvSource({"Rangareddy,Ranga Reddy", "Jangaon,Jangoan", "Warangal,Warangal", "Kozhikode(Calicut),Kozhikode",
            "Hissar,Hisar", "Khiri (Lakhimpur),Kheri", "Medinipur(E),Purba Medinipur"})
    void findsDistrictsWithSmallDifferences(String feed, String ours) {
        assertThat(PlaceMatcher.findDistrict(feed, Map.of(PlaceMatcher.normalize(ours), id))).contains(id);
    }

    @Test
    void doesNotGuess() {
        assertThat(PlaceMatcher.findDistrict("Medak", Map.of("medok", id))).as("short name").isEmpty();
        assertThat(PlaceMatcher.findDistrict("Rampurab", Map.of("rampuraa", id, "rampurac", UUID.randomUUID())))
                .as("two candidates").isEmpty();
        assertThat(PlaceMatcher.findDistrict("Nizamabad", Map.of("adilabad", id))).isEmpty();
    }
}
