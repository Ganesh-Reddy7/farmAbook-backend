package com.farmabook.farmAbook.tractor;

import com.farmabook.farmAbook.catalog.location.entity.District;
import com.farmabook.farmAbook.catalog.location.entity.State;
import com.farmabook.farmAbook.common.security.JwtUtil;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.tractor.entity.Tractor;
import com.farmabook.farmAbook.tractor.service.DieselFeedClient;
import com.farmabook.farmAbook.tractor.service.DieselFeedClient.FeedPrice;
import com.farmabook.farmAbook.tractor.service.DieselPriceStore;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * Diesel prices, estimates and the diesel of single jobs, over HTTP.
 * Needs Postgres with the files in db/ up to 2027-01-05-tractor-fuel-checks.sql applied. Everything is rolled back.
 */
@SpringBootTest(properties = {"mandi.feed.api-key=", "diesel.feed.url=", "news.feed.enabled=false"})
@AutoConfigureMockMvc
@Transactional
class TractorFuelFlowTest {

    private static final LocalDate TODAY = LocalDate.now();

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper json;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private EntityManager db;
    @Autowired private DieselPriceStore prices;

    private UUID user;
    private Farmer farmer;
    private Long tractor;

    @BeforeEach
    void setUp() {
        db.createNativeQuery("DELETE FROM diesel_prices").executeUpdate();
        User u = new User();
        u.setUsername("Anil");
        u.setPhone("0000000001");
        u.setEmail("anil@tractor.test");
        u.setPassword("-");
        db.persist(u);
        farmer = new Farmer();
        farmer.setUser(u);
        farmer.setName("Anil");
        db.persist(farmer);
        Tractor t = new Tractor();
        t.setFarmer(farmer);
        t.setModel("Test");
        t.setStatus("Active");
        db.persist(t);
        user = u.getUserId();
        tractor = t.getId();
    }

    private void livesIn(String state, String district) {
        Farmer f = db.find(Farmer.class, farmer.getId());
        f.setState(db.createQuery("from State where nameEn = :n", State.class).setParameter("n", state).getSingleResult());
        f.setDistrict(db.createQuery("from District where nameEn = :n and state = :s", District.class)
                .setParameter("n", district).setParameter("s", f.getState()).getSingleResult());
        db.flush();
    }

    private void today(LocalDate date, FeedPrice... rows) {
        prices.save(new DieselFeedClient.Feed(date, List.of(rows)));
    }

    private static FeedPrice price(String state, String district, String price) {
        return new FeedPrice(state, district, new BigDecimal(price));
    }

    @Test
    void usesThePriceOfTheDistrictThenOfTheStateThenTheOwnThenAUsualOne() throws Exception {
        assertThat(report().at("/price/source").asText()).isEqualTo("USUAL");
        buy(TODAY, 5, 5000); // mistyped, so not a price
        assertThat(report().at("/price/source").asText()).isEqualTo("USUAL");
        buy(TODAY.minusDays(1), 30, 3100);
        assertThat(report().at("/price/source").asText()).isEqualTo("OWN");
        assertThat(report().at("/price/perLitre").asDouble()).isEqualTo(103.33);

        livesIn("Telangana", "Mulugu");
        // The feed knows no Mulugu
        today(TODAY.minusDays(1), price("Telangana", "Telangana", "104.41"), price("Telangana", "Warangal", "103.2"));
        assertThat(report().at("/price/source").asText()).isEqualTo("AREA");
        assertThat(report().at("/price/place").asText()).isEqualTo("Telangana");
        assertThat(report().at("/price/perLitre").asDouble()).isEqualTo(104.41);

        livesIn("Telangana", "Warangal");
        assertThat(report().at("/price/place").asText()).isEqualTo("Warangal");
        today(TODAY, price("Telangana", "Warangal", "101"));
        assertThat(report().at("/price/perLitre").asDouble()).isEqualTo(101);
        assertThat(report().at("/price/date").asText()).isEqualTo(TODAY.toString());
        assertThat(report().at("/oddPurchases")).hasSize(1);

        db.createNativeQuery("UPDATE diesel_prices SET price_date = price_date - 40").executeUpdate();
        assertThat(report().at("/price/source").asText()).as("too old").isEqualTo("OWN");
    }

    @Test
    void ourSpellingWinsOverAnotherOneOfTheSameDistrict() throws Exception {
        livesIn("Karnataka", "Bengaluru Urban");
        today(TODAY, price("Karnataka", "Bangalore", "90"));
        assertThat(report().at("/price/perLitre").asDouble()).isEqualTo(90);
        today(TODAY, price("Karnataka", "Bangalore", "90"), price("Karnataka", "Bengaluru Urban", "91"));
        assertThat(report().at("/price/perLitre").asDouble()).isEqualTo(91);
    }

    @Test
    void theDieselOfAJobIsNotASecondExpense() throws Exception {
        livesIn("Telangana", "Warangal");
        today(TODAY, price("Telangana", "Warangal", "100"));
        String tool = response("POST", "/tractor-equipment", Map.of("type", "ROTAVATOR")).asText();
        Map<String, Object> body = job(TODAY, 4, tool);
        body.put("fuelLitres", 12.5);
        JsonNode saved = ok("POST", "/tractor-activities/create", body);
        assertThat(saved.at("/fuelCost").asDouble()).isEqualTo(1250);
        ok("POST", "/tractor-activities/create", job(TODAY, 1, tool));

        JsonNode equipment = response("GET", "/tractor-equipment", null).get(0);
        assertThat(equipment.at("/fuelJobs").asInt()).isEqualTo(1);
        assertThat(equipment.at("/fuelCost").asDouble()).isEqualTo(1250);
        assertThat(equipment.at("/expenses").asDouble()).isZero();
        assertThat(ok("GET", "/tractor/farmer/" + farmer.getId() + "/getTractorDetails", null).at("/0/totalExpenses").asDouble())
                .isZero();
        assertThat(ok("GET", "/tractor-activities/farmer/year-month-wise/" + farmer.getId() + "/activities", null)
                .at("/totalFuelCost").asDouble()).isEqualTo(1250);

        // A correction keeps the price of that day
        today(TODAY, price("Telangana", "Warangal", "110"));
        String fuel = "/tractor-activities/" + saved.at("/id").asLong() + "/fuel";
        ok("PUT", fuel, Map.of("litres", 10));
        assertThat(fuelCost(saved)).isEqualTo(1000);
        ok("PUT", fuel, Map.of());
        assertThat(fuelCost(saved)).isZero();
        assertThat(send("PUT", fuel, Map.of("litres", 0)).getStatus()).isEqualTo(400);
        body.put("fuelLitres", -3);
        assertThat(send("POST", "/tractor-activities/create", body).getStatus()).isEqualTo(400);

        Map<String, Object> rental = job(TODAY, 1, tool);
        rental.put("tractorId", null);
        long id = ok("POST", "/tractor-activities/create", rental).at("/id").asLong();
        assertThat(send("PUT", "/tractor-activities/" + id + "/fuel", Map.of("litres", 3)).getStatus()).isEqualTo(409);
    }

    @Test
    void learnsWhatTheTractorNeeds() throws Exception {
        assertThat(rate(report(), "ROTAVATOR")).isEqualTo(3);
        buy(TODAY.minusDays(40), 40, 4000);
        ok("POST", "/tractor-activities/create", job(TODAY.minusDays(35), 10, null));
        buy(TODAY.minusDays(30), 32, 3200);
        ok("POST", "/tractor-activities/create", job(TODAY.minusDays(25), 10, null));
        buy(TODAY.minusDays(2), 20, 2000);

        JsonNode report = report();
        assertThat(report.at("/ownAverage").asBoolean()).isTrue();
        assertThat(rate(report, "ROTAVATOR")).isEqualTo(3.6); // 72 litres for 20 acres
        assertThat(rate(report, "TRAILER")).isEqualTo(3.6);
        assertThat(rate(report, null)).isEqualTo(3.6);
        assertThat(report.at("/morePercent").isNull()).isTrue();
        assertThat(response("GET", "/tractor-fuel?tractorId=" + tractor, null).at("/ownAverage").asBoolean()).isTrue();
        double inMonths = 0;
        for (JsonNode month : report.at("/months")) inMonths += month.at("/litres").asDouble();
        assertThat(inMonths).isEqualTo(report.at("/litres").asDouble());
    }

    @Test
    void saysWhenTheTractorNeedsMoreThanBefore() throws Exception {
        for (int day : new int[]{200, 180, 160, 140}) {
            buy(TODAY.minusDays(day), 45, 4500);
            ok("POST", "/tractor-activities/create", job(TODAY.minusDays(day - 5), 15, null));
        }
        for (int day : new int[]{50, 30, 10}) {
            buy(TODAY.minusDays(day), 63, 6300);
            ok("POST", "/tractor-activities/create", job(TODAY.minusDays(day - 5), 15, null));
        }
        assertThat(report().at("/morePercent").asInt()).isEqualTo(40);
    }

    @Test
    void theDieselLeftIsEstimatedAndCorrected() throws Exception {
        assertThat(report().at("/tanks/0/litresLeft").isNull()).isTrue();
        buy(TODAY, 30, 3000);
        ok("POST", "/tractor-activities/create", job(TODAY, 4, null)); // 12 litres
        assertThat(left()).isEqualTo(18);

        check("LOST", 5);
        assertThat(left()).isEqualTo(13);
        check("LEFT", 10);
        assertThat(left()).isEqualTo(10);
        ok("POST", "/tractor-activities/create", job(TODAY, 1, null)); // on the same day, but later
        assertThat(left()).isEqualTo(7);
        check("EXTRA", 50);
        assertThat(left()).as("never below empty").isZero();

        JsonNode report = response("GET", "/tractor-fuel?tractorId=" + tractor, null);
        assertThat(report.at("/tanks/0/checkedOn").asText()).isEqualTo(TODAY.toString());
        assertThat(report.at("/checks")).hasSize(3);
        assertThat(report.at("/checks/0/kind").asText()).isEqualTo("EXTRA");
        assertThat(report.at("/checks/1/difference").asDouble()).isEqualTo(-3);
        ok("DELETE", "/tractor-fuel/checks/" + report.at("/checks/0/id").asText(), null);
        assertThat(left()).as("back to the check before").isEqualTo(7);

        // Lost diesel is not a second expense
        assertThat(report().at("/cost").asDouble()).isEqualTo(3000);
        assertThat(send("POST", "/tractor-fuel/checks", checkOf("LOST", 0)).getStatus()).isEqualTo(409);
        assertThat(send("POST", "/tractor-fuel/checks", checkOf("LEFT", -1)).getStatus()).isEqualTo(400);
        ok("DELETE", "/tractor/" + tractor, null);
    }

    private double left() throws Exception {
        return report().at("/tanks/0/litresLeft").asDouble();
    }

    private Map<String, Object> checkOf(String kind, double litres) {
        return Map.of("tractorId", tractor, "kind", kind, "litres", litres);
    }

    private void check(String kind, double litres) throws Exception {
        ok("POST", "/tractor-fuel/checks", checkOf(kind, litres));
    }

    @Test
    void aMistypedPurchaseCanBeCorrected() throws Exception {
        buy(TODAY, 5, 5000);
        JsonNode odd = report().at("/oddPurchases/0");
        assertThat(odd.at("/perLitre").asDouble()).isEqualTo(1000);
        String path = "/tractor-fuel/purchases/" + odd.at("/expenseId").asLong();
        assertThat(send("PUT", path, Map.of("litres", 50)).getStatus()).isEqualTo(400);
        ok("PUT", path, Map.of("litres", 50, "cost", 5000));
        assertThat(report().at("/oddPurchases")).isEmpty();
        assertThat(report().at("/paidPerLitre").asDouble()).isEqualTo(100);
    }

    private double fuelCost(JsonNode saved) throws Exception {
        for (JsonNode one : ok("GET", "/tractor-activities/farmer/" + farmer.getId(), null)) {
            if (one.at("/id").equals(saved.at("/id"))) return one.at("/fuelCost").asDouble();
        }
        throw new AssertionError("return is gone");
    }

    private static double rate(JsonNode report, String type) {
        for (JsonNode rate : report.at("/rates")) {
            JsonNode of = rate.at("/equipmentType");
            if (type == null ? of.isNull() : type.equals(of.asText())) return rate.at("/litres").asDouble();
        }
        throw new AssertionError("no rate for " + type);
    }

    private JsonNode report() throws Exception {
        return response("GET", "/tractor-fuel", null);
    }

    private void buy(LocalDate date, double litres, double cost) throws Exception {
        ok("POST", "/tractor-expenses", Map.of("farmerId", farmer.getId(), "tractorId", tractor,
                "expenseDate", date.toString(), "type", "Fuel", "litres", litres, "cost", cost));
    }

    private Map<String, Object> job(LocalDate date, double acres, String equipmentId) {
        Map<String, Object> body = new HashMap<>(Map.of("farmerId", farmer.getId(), "activityDate", date.toString(),
                "clientName", "Ramesh", "acresWorked", acres, "amountEarned", 1000, "tractorId", tractor));
        body.put("equipmentId", equipmentId);
        return body;
    }

    private JsonNode response(String method, String path, Object body) throws Exception {
        return ok(method, path, body).at("/response");
    }

    private JsonNode ok(String method, String path, Object body) throws Exception {
        var response = send(method, path, body);
        assertThat(response.getStatus()).as(method + " " + path + ": " + response.getContentAsString()).isLessThan(300);
        String text = response.getContentAsString();
        return text.isEmpty() ? json.nullNode() : json.readTree(text);
    }

    /** Clears the session around each call, so every request reads from the database as in real life. */
    private MockHttpServletResponse send(String method, String path, Object body) throws Exception {
        db.flush();
        db.clear();
        var call = request(HttpMethod.valueOf(method), "/api" + path)
                .header("Authorization", "Bearer " + jwtUtil.generateToken(user.toString(), Set.of("FARMER"), 5));
        if (body != null) {
            call.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        }
        var response = mockMvc.perform(call).andReturn().getResponse();
        db.flush();
        return response;
    }
}
