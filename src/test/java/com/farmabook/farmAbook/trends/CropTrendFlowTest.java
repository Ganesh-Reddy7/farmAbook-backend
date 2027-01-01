package com.farmabook.farmAbook.trends;

import com.farmabook.farmAbook.common.security.JwtUtil;
import com.farmabook.farmAbook.common.util.FinancialYear;
import com.farmabook.farmAbook.identity.entity.User;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * What farmers sow, counted at a place of their own so that real records cannot change the results.
 * Needs Postgres with the files in db/ up to 2027-01-24-crop-trends.sql applied. Everything is rolled back.
 */
@SpringBootTest(properties = {"mandi.feed.api-key=", "diesel.feed.url=", "news.feed.enabled=false"})
@AutoConfigureMockMvc
@Transactional
class CropTrendFlowTest {

    private static final int YEAR = FinancialYear.of(LocalDate.now()).startYear();

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper json;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private EntityManager db;
    @Autowired private JdbcTemplate jdbc;

    private final UUID state = UUID.randomUUID();
    private final UUID district = UUID.randomUUID();
    private final UUID mandal = UUID.randomUUID();
    private final UUID village = UUID.randomUUID();
    private final UUID otherVillage = UUID.randomUUID();
    private final List<UUID> parcels = new ArrayList<>();
    private User user;

    @BeforeEach
    void setUp() {
        jdbc.update("DELETE FROM government_crop_areas");
        jdbc.update("INSERT INTO states (id, state_code, name_en, state_or_ut) VALUES (?, 'T1', 'Test State', 'S')", state);
        jdbc.update("""
                INSERT INTO districts (id, district_code, state_id, state_code, name_en)
                VALUES (?, 'T1', ?, 'T1', 'Test District')""", district, state);
        jdbc.update("""
                INSERT INTO sub_districts (id, sub_district_code, district_id, state_id, district_code, state_code, name_en)
                VALUES (?, 'T1', ?, ?, 'T1', 'T1', 'Test Mandal')""", mandal, district, state);
        for (UUID id : List.of(village, otherVillage)) {
            jdbc.update("""
                    INSERT INTO villages (id, village_code, sub_district_id, district_id, state_id, sub_district_code,
                                          district_code, state_code, name_en)
                    VALUES (?, ?, ?, ?, ?, 'T1', 'T1', 'T1', 'Test Village')""",
                    id, id == village ? "T1" : "T2", mandal, district, state);
        }
        // Four farmers in the village, one more in the mandal
        for (int i = 0; i < 5; i++) {
            farmer("600000000" + i, i < 4 ? village : otherVillage);
        }
    }

    private void farmer(String phone, UUID village) {
        User u = new User();
        u.setUsername("Anil");
        u.setPhone(phone);
        u.setEmail(phone + "@trends.test");
        u.setPassword("-");
        db.persist(u);
        db.flush();
        UUID farmer = UUID.randomUUID();
        UUID parcel = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO farmer (farmer_id, user_id, name, profile_setup_percentage, is_profile_complete, created_at, updated_at)
                VALUES (?, ?, 'Anil', 0, false, now(), now())""", farmer, u.getUserId());
        jdbc.update("""
                INSERT INTO parcels (parcel_id, farmer_id, state_id, district_id, sub_district_id, village_id, is_active)
                VALUES (?, ?, ?, ?, ?, ?, true)""", parcel, farmer, state, district, mandal, village);
        parcels.add(parcel);
        user = user == null ? u : user;
    }

    /** @param nth which one of the crops with this name */
    private UUID crop(String name, int nth) {
        return jdbc.queryForList("SELECT id FROM crops WHERE crop_name = ? ORDER BY id", UUID.class, name).get(nth);
    }

    private void sow(int farmer, UUID crop, int year, String season, double acres) {
        jdbc.update("""
                INSERT INTO parcel_crop_cycles (cycle_id, parcel_id, crop_id, year, season, area, is_active, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, true, now(), now())""",
                UUID.randomUUID(), parcels.get(farmer), crop, year, season, acres);
    }

    private JsonNode ask(String path) throws Exception {
        var response = mockMvc.perform(get("/api/trends/crops" + path)
                .header("Authorization", "Bearer " + jwtUtil.generateToken(user.getUserId().toString(), Set.of("FARMER"), 5)))
                .andReturn().getResponse();
        String body = response.getContentAsString(StandardCharsets.UTF_8);
        assertThat(response.getStatus()).as(body).isEqualTo(200);
        return json.readTree(body).at("/response");
    }

    private static List<String> names(JsonNode crops) {
        List<String> names = new ArrayList<>();
        crops.forEach(crop -> names.add(crop.at("/cropName").asText()));
        return names;
    }

    /** Every farmer has maize, four have rice, two have onion. */
    private void season() {
        for (int i = 0; i < 5; i++) {
            sow(i, crop("Maize", 0), YEAR, "KHARIF", 1);
        }
        for (int i = 0; i < 4; i++) {
            sow(i, crop("Rice", i % 3), YEAR, "KHARIF", 2.5);
        }
        sow(0, crop("Onion", 0), YEAR, "RABI", 20);
        sow(1, crop("Onion", 0), YEAR, "RABI", 20);
    }

    @Test
    void countsTheCropsOfTheMandal() throws Exception {
        season();
        JsonNode mandal = ask("");
        assertThat(mandal.at("/level").asText()).isEqualTo("SUB_DISTRICT");
        assertThat(mandal.at("/enough").asBoolean()).isTrue();
        assertThat(mandal.at("/farmers").asInt()).isEqualTo(5);
        assertThat(mandal.at("/places").findValuesAsText("name"))
                .containsExactly("Test Village", "Test Mandal", "Test District", "Test State", "null");
        // The three kinds of rice are one crop, and onion has too few farmers
        assertThat(names(mandal.at("/crops"))).containsExactly("Rice", "Maize");
        JsonNode rice = mandal.at("/crops/0");
        assertThat(rice.at("/acres").asDouble()).isEqualTo(10);
        assertThat(rice.at("/farmers").asInt()).isEqualTo(4);
        assertThat(rice.at("/share").asDouble()).isEqualTo(66.7);

        assertThat(names(ask("?level=STATE&season=KHARIF").at("/crops"))).containsExactly("Rice", "Maize");
        assertThat(ask("?season=SUMMER").at("/enough").asBoolean()).isFalse();
    }

    @Test
    void tellsNothingAboutAPlaceWithFewFarmers() throws Exception {
        season();
        JsonNode village = ask("?level=VILLAGE");
        assertThat(village.at("/level").asText()).isEqualTo("VILLAGE");
        assertThat(village.at("/enough").asBoolean()).isFalse();
        assertThat(village.at("/farmers").isNull()).isTrue();
        assertThat(village.at("/crops")).isEmpty();

        // A closed account and a removed crop do not count
        jdbc.update("UPDATE users SET is_active = false WHERE phone = '6000000004'");
        assertThat(ask("").at("/enough").asBoolean()).isFalse();
    }

    @Test
    void comparesTheShareWithTheYearBefore() throws Exception {
        for (int i = 0; i < 5; i++) {
            sow(i, crop("Maize", 0), YEAR - 1, "KHARIF", 1);
            sow(i, crop("Rice", 0), YEAR - 1, "KHARIF", 1);
            sow(i, crop("Maize", 0), YEAR, "KHARIF", 1);
            sow(i, crop("Rice", 0), YEAR, "KHARIF", 3);
        }
        JsonNode rice = ask("?season=KHARIF").at("/crops/0");
        assertThat(rice.at("/share").asDouble()).isEqualTo(75);
        assertThat(rice.at("/shareBefore").asDouble()).isEqualTo(50);
        assertThat(rice.at("/demand/reasons").toString()).contains("MORE_SOWN");
        // This year is not over yet
        assertThat(ask("").at("/crops/0/shareBefore").isNull()).isTrue();
    }

    @Test
    void addsThePricesOfTheState() throws Exception {
        season();
        // Newer than any real price
        LocalDate today = LocalDate.now().plusDays(1);
        UUID commodity = UUID.randomUUID();
        jdbc.update("INSERT INTO mandi_commodities (id, name, crop_id) VALUES (?, 'Test Paddy', ?)", commodity, crop("Rice", 1));
        Integer item = jdbc.queryForObject("""
                INSERT INTO mandi_items (commodity_id, variety, grade) VALUES (?, 'Other', 'FAQ') RETURNING item_no""",
                Integer.class, commodity);
        for (int i = 0; i < 3; i++) {
            Integer market = jdbc.queryForObject("""
                    INSERT INTO mandi_markets (state_id, district_id, district_name, name)
                    VALUES (?, ?, 'Test District', ?) RETURNING market_no""", Integer.class, state, district, "Market " + i);
            jdbc.update("INSERT INTO mandi_daily_prices VALUES (?, ?, ?, 2900, 3100, 3000)", item, market, today);
            // A week before, and a month before in case real prices go back that far
            for (int days : List.of(7, 30)) {
                jdbc.update("INSERT INTO mandi_daily_prices VALUES (?, ?, ?, 2400, 2600, 2500)", item, market,
                        today.minusDays(days));
            }
        }
        JsonNode demand = ask("").at("/crops/0/demand");
        assertThat(demand.at("/commodityId").asText()).isEqualTo(commodity.toString());
        assertThat(demand.at("/price").asInt()).isEqualTo(3000);
        assertThat(demand.at("/change").asDouble()).isEqualTo(20);
        assertThat(demand.at("/level").asText()).isEqualTo("HIGH");
        assertThat(ask("").at("/crops/1/demand/level").asText()).isEqualTo("UNKNOWN");

        JsonNode rice = ask("/" + crop("Rice", 0));
        assertThat(rice.at("/stateName").asText()).isEqualTo("Test State");
        assertThat(rice.at("/demand/price").asInt()).isEqualTo(3000);
        assertThat(rice.at("/levels/0/acres").isNull()).isTrue();
        assertThat(rice.at("/levels/1/rank").asInt()).isEqualTo(1);
        assertThat(rice.at("/levels/1/crops").asInt()).isEqualTo(2);
        assertThat(ask("/" + crop("Onion", 0)).at("/levels/1/acres").isNull()).isTrue();
    }

    @Test
    void governmentFiguresAreReadyForTheDay() throws Exception {
        JsonNode none = ask("?source=GOVERNMENT");
        assertThat(none.at("/year").isNull()).isTrue();
        assertThat(none.at("/enough").asBoolean()).isFalse();
        assertThat(none.at("/level").asText()).isEqualTo("DISTRICT");
        assertThat(ask("/" + crop("Rice", 0) + "?source=GOVERNMENT").at("/year").isNull()).isTrue();

        for (var row : List.of(List.of(2022, "Rice", 300), List.of(2022, "Maize", 100), List.of(2021, "Rice", 100),
                List.of(2021, "Maize", 100))) {
            jdbc.update("INSERT INTO government_crop_areas VALUES (?, ?, ?, 'KHARIF', ?)", district,
                    crop((String) row.get(1), 0), row.get(0), row.get(2));
        }
        JsonNode district = ask("?source=GOVERNMENT&level=VILLAGE&year=" + YEAR);
        assertThat(district.at("/year").asInt()).isEqualTo(2022);
        assertThat(district.at("/farmers").isNull()).isTrue();
        assertThat(names(district.at("/crops"))).containsExactly("Rice", "Maize");
        assertThat(district.at("/crops/0/share").asDouble()).isEqualTo(75);
        assertThat(district.at("/crops/0/shareBefore").asDouble()).isEqualTo(50);
        assertThat(names(ask("?source=GOVERNMENT&level=INDIA").at("/crops"))).containsExactly("Rice", "Maize");
        assertThat(ask("/" + crop("Rice", 0) + "?source=GOVERNMENT").at("/levels").size()).isEqualTo(3);
    }

    @Test
    void withoutAPlaceThereIsOnlyIndia() throws Exception {
        jdbc.update("DELETE FROM parcels WHERE parcel_id = ?", parcels.get(0));
        JsonNode india = ask("?level=VILLAGE");
        assertThat(india.at("/level").asText()).isEqualTo("INDIA");
        assertThat(india.at("/places").size()).isEqualTo(1);
    }
}
