package com.farmabook.farmAbook.mandi;

import com.farmabook.farmAbook.catalog.crop.entity.CropCategory;
import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;
import com.farmabook.farmAbook.common.security.JwtUtil;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.mandi.service.MandiImportJob;
import com.farmabook.farmAbook.market.dto.PriceSuggestionDTO;
import com.farmabook.farmAbook.market.enums.PriceBasis;
import com.farmabook.farmAbook.market.service.PriceSuggestionService;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * From the feed to the app, with a local stand-in for data.gov.in.
 * Needs Postgres with the files in db/ applied. Everything is rolled back.
 */
@SpringBootTest(properties = {"mandi.feed.api-key=test-key", "news.feed.enabled=false"})
@AutoConfigureMockMvc
@Transactional
class MandiFlowTest {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    /** Newer than any real price, so data already in the database cannot change the results. */
    private static final LocalDate TODAY = LocalDate.now().plusDays(1);
    private static final List<String> ROWS = new ArrayList<>();
    private static final List<String> QUERIES = new ArrayList<>();
    private static HttpServer server;

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper json;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private EntityManager db;
    @Autowired private MandiImportJob importJob;
    @Autowired private PriceSuggestionService priceSuggestionService;

    private UUID user;

    /** Sends at most two rows per call, like a key with a low limit. */
    @DynamicPropertySource
    static void feed(DynamicPropertyRegistry registry) throws Exception {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/feed", exchange -> {
            String query = exchange.getRequestURI().getQuery();
            QUERIES.add(query);
            int offset = Integer.parseInt(query.replaceAll(".*offset=(\\d+).*", "$1"));
            String page = String.join(",", ROWS.stream().skip(offset).limit(2).toList());
            byte[] body = "{\"total\":%d,\"records\":[%s]}".formatted(ROWS.size(), page).getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        registry.add("mandi.feed.url", () -> "http://localhost:" + server.getAddress().getPort() + "/feed");
    }

    @AfterAll
    static void stop() {
        server.stop(0);
    }

    @BeforeEach
    void setUp() {
        ROWS.clear();
        QUERIES.clear();
        User account = new User();
        account.setUserId(UUID.randomUUID());
        account.setUsername("Mandi test");
        account.setPhone("7000000001");
        account.setPassword("x");
        account.setEmail("mandi@test.example");
        db.persist(account);
        db.flush();
        user = account.getUserId();
    }

    private void row(String state, String district, String market, LocalDate day, int modal) {
        ROWS.add("""
                {"state":"%s","district":"%s","market":"%s","commodity":"Test Grain(Whole)","variety":"Other","grade":"FAQ",
                 "arrival_date":"%s","min_price":"%d","max_price":"%d","modal_price":"%d"}"""
                .formatted(state, district, market, DAY.format(day), modal - 100, modal + 100, modal));
    }

    private JsonNode ok(String method, String path) throws Exception {
        var answer = mockMvc.perform(request(HttpMethod.valueOf(method), "/api/mandi" + path)
                .header("Authorization", "Bearer " + jwtUtil.generateToken(user.toString(), Set.of("FARMER"), 60_000))).andReturn().getResponse();
        assertThat(answer.getStatus()).as(answer.getContentAsString()).isEqualTo(200);
        return json.readTree(answer.getContentAsString(StandardCharsets.UTF_8)).path("response");
    }

    private JsonNode grain(JsonNode overview) {
        for (JsonNode commodity : overview.path("commodities")) {
            if (commodity.path("name").asText().equals("Test Grain(Whole)")) return commodity;
        }
        return null;
    }

    private UUID id(String table, String name) {
        return (UUID) db.createNativeQuery("select id from " + table + " where name_en = :name", UUID.class)
                .setParameter("name", name).getSingleResult();
    }

    @Test
    void importedPricesReachTheAppAndTheEMarket() throws Exception {
        row("Telangana", "Warangal", "Warangal", TODAY.minusDays(1), 2000);
        row("Telangana", "Warangal", "Warangal", TODAY, 2200);
        row("Telangana", "Rangareddy", "Tandur", TODAY.minusDays(2), 2400);
        row("Chattisgarh", "Raipur", "Raipur", TODAY, 1800);
        row("Atlantis", "Deep", "Sea", TODAY, 9000);
        importJob.run();
        assertThat(QUERIES).as("pages").hasSize(3).allMatch(q -> q.contains("api-key=test-key"));
        importJob.run();

        JsonNode india = ok("GET", "/overview");
        assertThat(india.path("updatedOn").asText()).isEqualTo(TODAY.toString());
        assertThat(grain(india).path("markets").asInt()).isEqualTo(3);
        assertThat(grain(india).path("lowest").decimalValue()).isEqualByComparingTo("1800");

        UUID telangana = id("states", "Telangana");
        JsonNode grain = grain(ok("GET", "/overview?stateId=" + telangana));
        assertThat(grain.path("average").asInt()).isEqualTo(2300);
        assertThat(grain.path("change").asInt()).as("only Warangal can be compared").isEqualTo(200);
        assertThat(grain(ok("GET", "/overview?stateId=" + id("states", "Kerala")))).isNull();

        String path = "/commodities/" + grain.path("id").asText();
        JsonNode detail = ok("GET", path + "?stateId=" + telangana);
        assertThat(detail.at("/markets")).hasSize(2);
        assertThat(detail.at("/markets/0/market").asText()).as("best price first").isEqualTo("Tandur");
        assertThat(detail.at("/markets/1/change").asInt()).isEqualTo(200);
        JsonNode rangaReddy = ok("GET", path + "?stateId=" + telangana + "&districtId=" + id("districts", "Ranga Reddy"));
        assertThat(rangaReddy.at("/markets")).as("spelled differently").hasSize(1);

        JsonNode trend = ok("GET", path + "/trend?marketId=" + detail.at("/markets/1/marketId").asText());
        assertThat(trend).as("imported twice, saved once").hasSize(2);
        assertThat(trend.at("/1/average").asInt()).isEqualTo(2200);

        ok("PUT", path + "/follow");
        ok("PUT", path + "/follow");
        assertThat(ok("GET", "/overview").at("/commodities/0/name").asText()).isEqualTo("Test Grain(Whole)");
        ok("DELETE", path + "/follow");
        assertThat(grain(ok("GET", "/overview")).path("followed").asBoolean()).isFalse();
    }

    /** The changes of Test Grain(Whole) in Telangana. */
    private JsonNode changes(String period) throws Exception {
        return ok("GET", "/changes?period=" + period + "&stateId=" + id("states", "Telangana"));
    }

    private JsonNode grainChange(String period) throws Exception {
        for (JsonNode commodity : changes(period).path("changes")) {
            if (commodity.path("name").asText().equals("Test Grain(Whole)")) return commodity;
        }
        return null;
    }

    @Test
    void theBiggestChangesAreOfADayAWeekAndAMonth() throws Exception {
        int[] before = {1000, 2000, 3000};
        for (int i = 0; i < 3; i++) {
            row("Telangana", "Warangal", "M" + i, TODAY.minusDays(33), before[i] / 2);
            row("Telangana", "Warangal", "M" + i, TODAY.minusDays(9), before[i]);
            row("Telangana", "Warangal", "M" + i, TODAY.minusDays(2), before[i] + 300);
            row("Telangana", "Warangal", "M" + i, TODAY, before[i] + 200);
        }
        row("Telangana", "Warangal", "New", TODAY, 9000);
        importJob.run();

        JsonNode day = grainChange("DAY");
        assertThat(day.path("change").asInt()).isEqualTo(-100);
        assertThat(day.path("changePercent").decimalValue()).as("without the new market").isEqualByComparingTo("-4.3");
        assertThat(day.path("comparedMarkets").asInt()).isEqualTo(3);
        assertThat(day.path("markets").asInt()).isEqualTo(4);
        JsonNode overview = grain(ok("GET", "/overview?stateId=" + id("states", "Telangana")));
        assertThat(overview.path("changePercent")).isEqualTo(day.path("changePercent"));

        assertThat(grainChange("WEEK").path("changePercent").decimalValue()).isEqualByComparingTo("10.0");
        assertThat(grainChange("MONTH").path("changePercent").decimalValue()).isEqualByComparingTo("120.0");
        assertThat(changes("DAY").path("availableOn").isNull()).isTrue();

        double largest = Double.MAX_VALUE;
        for (JsonNode commodity : ok("GET", "/changes").path("changes")) {
            double size = Math.abs(commodity.path("changePercent").asDouble());
            assertThat(size).isPositive().isLessThanOrEqualTo(largest);
            largest = size;
        }
    }

    @Test
    void fewMarketsCountOnlyInADistrict() throws Exception {
        row("Telangana", "Warangal", "Warangal", TODAY.minusDays(1), 2000);
        row("Telangana", "Warangal", "Warangal", TODAY, 2200);
        importJob.run();
        assertThat(grainChange("DAY")).isNull();
        UUID district = db.createNativeQuery("select district_id from mandi_markets where name = 'Warangal' and district_name = 'Warangal'", UUID.class)
                .setMaxResults(1).getSingleResult() instanceof UUID found ? found : null;
        JsonNode own = ok("GET", "/changes?districtId=" + district).path("changes");
        assertThat(own.toString()).contains("Test Grain(Whole)");
    }

    @Test
    void thePeriodStartsWhenThereAreOldEnoughPrices() throws Exception {
        db.createNativeQuery("delete from mandi_daily_prices").executeUpdate();
        assertThat(changes("DAY").path("updatedOn").isNull()).isTrue();
        row("Telangana", "Warangal", "Warangal", TODAY.minusDays(3), 2000);
        row("Telangana", "Warangal", "Warangal", TODAY, 2200);
        importJob.run();
        assertThat(changes("WEEK").path("availableOn").asText()).isEqualTo(TODAY.plusDays(4).toString());
        assertThat(changes("WEEK").path("changes")).isEmpty();
        assertThat(changes("MONTH").path("availableOn").asText()).isEqualTo(TODAY.plusDays(27).toString());
        assertThat(changes("DAY").path("availableOn").isNull()).isTrue();
    }

    @Test
    void theTrendCanBeForOneVariety() throws Exception {
        row("Telangana", "Warangal", "Warangal", TODAY.minusDays(1), 2000);
        row("Telangana", "Warangal", "Warangal", TODAY, 2200);
        ROWS.add(ROWS.get(1).replace("Other", "Fine").replace("2200", "3000").replace("2300", "3100"));
        importJob.run();
        JsonNode grain = grain(ok("GET", "/overview"));
        String path = "/commodities/" + grain.path("id").asText();
        JsonNode markets = ok("GET", path).at("/markets");
        assertThat(markets).hasSize(2);
        String trend = path + "/trend?marketId=" + markets.at("/0/marketId").asText();
        assertThat(ok("GET", trend).at("/1/average").asInt()).as("both").isEqualTo(2600);
        JsonNode other = ok("GET", trend + "&variety=Other&grade=FAQ");
        assertThat(other).hasSize(2);
        assertThat(other.at("/1/average").asInt()).isEqualTo(2200);
        assertThat(ok("GET", trend + "&variety=Fine&grade=FAQ")).hasSize(1);
        assertThat(ok("GET", trend + "&variety=")).as("no such variety").isEmpty();
    }

    @Test
    void correctedPricesReplaceTheOldOnes() throws Exception {
        row("Telangana", "Warangal", "Warangal", TODAY, 2000);
        importJob.run();
        ROWS.clear();
        row("Telangana", "Warangal", "Warangal", TODAY, 2100);
        importJob.run();
        assertThat(grain(ok("GET", "/overview")).path("average").asInt()).isEqualTo(2100);
    }

    @Test
    void sownCropsFindTheirPrices() throws Exception {
        row("Telangana", "Warangal", "Warangal", TODAY, 7000);
        ROWS.set(0, ROWS.get(0).replace("Test Grain(Whole)", "Cotton"));
        importJob.run();
        List<String> found = new ArrayList<>();
        for (JsonNode commodity : ok("GET", "/overview").path("commodities")) {
            if (commodity.path("name").asText().equals("Cotton")) {
                commodity.path("farmCropIds").forEach(id -> found.add(id.asText()));
            }
        }
        // One price for both kinds of cotton in our crop list
        assertThat(found).containsExactlyInAnyOrder(
                crop("900100").toString(), crop("900500").toString());
    }

    private UUID crop(String code) {
        return (UUID) db.createNativeQuery("select id from crops where crop_code = :code", UUID.class)
                .setParameter("code", code).getSingleResult();
    }

    @Test
    void followedCropsStayWhenTheRegionHasNoPrice() throws Exception {
        row("Telangana", "Warangal", "Warangal", TODAY, 2000);
        importJob.run();
        ok("PUT", "/commodities/" + grain(ok("GET", "/overview")).path("id").asText() + "/follow");
        JsonNode kerala = ok("GET", "/overview?stateId=" + id("states", "Kerala"));
        assertThat(grain(kerala)).isNull();
        assertThat(kerala.at("/followedWithoutPrice/0/name").asText()).isEqualTo("Test Grain(Whole)");
        assertThat(ok("GET", "/overview").path("followedWithoutPrice")).isEmpty();
    }

    @Test
    void varietiesAndGradesKeepTheirOwnPrices() throws Exception {
        row("Telangana", "Warangal", "Warangal", TODAY, 2000);
        row("Telangana", "Warangal", "Warangal", TODAY, 2300);
        ROWS.set(1, ROWS.get(1).replace("\"FAQ\"", "\"Medium\""));
        row("Telangana", "Warangal", "Warangal", TODAY, 2600);
        ROWS.set(2, ROWS.get(2).replace("\"Other\"", "\"Fine\""));
        importJob.run();
        JsonNode grain = grain(ok("GET", "/overview"));
        assertThat(grain.path("markets").asInt()).isEqualTo(1);
        JsonNode markets = ok("GET", "/commodities/" + grain.path("id").asText()).path("markets");
        assertThat(markets).hasSize(3);
        assertThat(markets.at("/0/variety").asText()).isEqualTo("Fine");
        assertThat(markets.at("/1/grade").asText()).isEqualTo("Medium");
        assertThat(markets.at("/2/modal").asInt()).isEqualTo(2000);
    }

    @Test
    void theEMarketSuggestsTheMandiPrice() {
        row("Telangana", "Warangal", "A", TODAY, 2000);
        row("Telangana", "Warangal", "B", TODAY, 2200);
        importJob.run();
        CropMetaData crop = new CropMetaData();
        crop.setCropCode("MANDI-TEST");
        crop.setCropName("Test grain");
        crop.setCategory(db.createQuery("select c from CropCategory c", CropCategory.class).setMaxResults(1).getSingleResult());
        crop.setVernacularNames(Map.of());
        db.persist(crop);
        db.flush();
        db.createNativeQuery("update mandi_commodities set crop_id = :crop where name = 'Test Grain(Whole)'")
                .setParameter("crop", crop.getId()).executeUpdate();
        UUID telangana = id("states", "Telangana");
        assertThat(priceSuggestionService.suggest(crop.getId(), telangana).basis()).as("two markets are too few").isNull();

        ROWS.clear();
        row("Telangana", "Warangal", "C", TODAY, 2500);
        importJob.run();
        PriceSuggestionDTO suggestion = priceSuggestionService.suggest(crop.getId(), telangana);
        assertThat(suggestion.basis()).isEqualTo(PriceBasis.MANDI);
        assertThat(suggestion.suggested()).isEqualByComparingTo("2200");
        assertThat(suggestion.samples()).isEqualTo(3);
    }
}
