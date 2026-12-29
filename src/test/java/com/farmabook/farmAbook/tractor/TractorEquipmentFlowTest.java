package com.farmabook.farmAbook.tractor;

import com.farmabook.farmAbook.common.security.JwtUtil;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.tractor.entity.Tractor;
import com.farmabook.farmAbook.tractor.entity.TractorClient;
import com.farmabook.farmAbook.tractor.enums.ClientType;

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

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * What equipment earns and costs, over HTTP.
 * Needs Postgres with the files in db/ up to 2027-01-03-pause-tractor-job.sql applied. Everything is rolled back.
 */
@SpringBootTest(properties = {"mandi.feed.api-key=", "news.feed.enabled=false"})
@AutoConfigureMockMvc
@Transactional
class TractorEquipmentFlowTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper json;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private EntityManager db;

    private UUID user;
    private Long farmer;
    private Long tractor;

    @BeforeEach
    void setUp() {
        User u = new User();
        u.setUsername("Anil");
        u.setPhone("0000000001");
        u.setEmail("anil@tractor.test");
        u.setPassword("-");
        db.persist(u);
        Farmer f = new Farmer();
        f.setUser(u);
        f.setName("Anil");
        db.persist(f);
        Tractor t = new Tractor();
        t.setFarmer(f);
        t.setModel("Test");
        t.setStatus("Active");
        db.persist(t);
        db.flush();
        user = u.getUserId();
        farmer = f.getId();
        tractor = t.getId();
    }

    @Test
    void earnsWithTheTractorAndWhenRentedOutAlone() throws Exception {
        String tool = add("ROTAVATOR", "Blue one");
        add("PLOUGH", null);
        long work = saveReturn(tractor, tool, 3000).at("/id").asLong();
        JsonNode rental = saveReturn(null, tool, 1000);
        assertThat(rental.at("/tractorId").isNull()).isTrue();
        assertThat(rental.at("/equipmentName").asText()).isEqualTo("Blue one");
        ok("POST", "/tractor-activities/add-payment?activityId=" + work + "&paymentAmount=2500", null);
        expense(null, tool, 400);
        expense(tractor, null, 999); // diesel of the tractor

        JsonNode list = response("GET", "/tractor-equipment", null);
        assertThat(list).hasSize(2);
        JsonNode first = list.get(0);
        assertThat(first.at("/type").asText()).isEqualTo("ROTAVATOR");
        assertThat(first.at("/jobs").asInt()).isEqualTo(2);
        assertThat(first.at("/rentals").asInt()).isEqualTo(1);
        assertThat(first.at("/acres").decimalValue()).isEqualByComparingTo("4");
        assertThat(first.at("/returns").decimalValue()).isEqualByComparingTo("4000");
        assertThat(first.at("/received").decimalValue()).isEqualByComparingTo("2500");
        assertThat(first.at("/balance").decimalValue()).isEqualByComparingTo("1500");
        assertThat(first.at("/expenses").decimalValue()).isEqualByComparingTo("400");
        assertThat(list.get(1).at("/jobs").asInt()).isZero();

        // The rental counts for the farmer, not for the tractor
        JsonNode totals = ok("GET", "/tractor-activities/farmer/year-month-wise/" + farmer + "/activities", null);
        assertThat(totals.at("/totalAmountToBeReceived").asDouble()).isEqualTo(4000);
        JsonNode tractors = ok("GET", "/tractor/farmer/" + farmer + "/getTractorDetails", null);
        assertThat(tractors.at("/0/totalReturns").asDouble()).isEqualTo(3000);
        assertThat(tractors.at("/0/totalExpenses").asDouble()).isEqualTo(999);
    }

    @Test
    void anOldReturnGetsItsEquipmentLater() throws Exception {
        String tool = add("PLOUGH", null);
        long id = saveReturn(tractor, null, 3000).at("/id").asLong();
        ok("PUT", "/tractor-activities/" + id + "/equipment", Map.of("equipmentId", tool));
        assertThat(response("GET", "/tractor-equipment", null).at("/0/jobs").asInt()).isEqualTo(1);
        ok("PUT", "/tractor-activities/" + id + "/equipment", Map.of());
        assertThat(response("GET", "/tractor-equipment", null).at("/0/jobs").asInt()).isZero();

        long rental = saveReturn(null, tool, 500).at("/id").asLong();
        assertThat(send("PUT", "/tractor-activities/" + rental + "/equipment", Map.of()).getStatus())
                .as("a rental needs its equipment").isEqualTo(409);
    }

    @Test
    void removedEquipmentKeepsItsReturnsButTakesNoNewOnes() throws Exception {
        String tool = add("TRAILER", null);
        saveReturn(null, tool, 700);
        ok("DELETE", "/tractor-equipment/" + tool, null);
        assertThat(response("GET", "/tractor-equipment", null)).isEmpty();
        JsonNode saved = ok("GET", "/tractor-activities/farmer/" + farmer, null).get(0);
        assertThat(saved.at("/equipmentType").asText()).isEqualTo("TRAILER");
        assertThat(send("POST", "/tractor-activities/create", activity(null, tool, 5)).getStatus()).isEqualTo(409);
    }

    @Test
    void equipmentIsCheckedAndChanged() throws Exception {
        assertThat(send("POST", "/tractor-equipment", Map.of("type", "OTHER")).getStatus()).isEqualTo(409);
        assertThat(send("POST", "/tractor-equipment", Map.of("name", "x")).getStatus()).isEqualTo(400);
        assertThat(send("POST", "/tractor-equipment", Map.of("type", "PLOUGH", "purchaseCost", -1)).getStatus()).isEqualTo(400);
        String tool = add("PLOUGH", null);
        ok("PUT", "/tractor-equipment/" + tool,
                Map.of("type", "OTHER", "name", " Ridger ", "purchaseCost", 25000, "purchaseDate", "2024-05-01"));
        JsonNode changed = response("GET", "/tractor-equipment", null).get(0);
        assertThat(changed.at("/name").asText()).isEqualTo("Ridger");
        assertThat(changed.at("/purchaseDate").asText()).isEqualTo("2024-05-01");
    }

    @Test
    void aPlannedJobKeepsItsEquipment() throws Exception {
        String tool = add("ROTAVATOR", "Blue one");
        TractorClient client = new TractorClient();
        client.setFarmer(db.find(Farmer.class, farmer));
        client.setName("Ramesh");
        client.setClientType(ClientType.NORMAL);
        db.persist(client);
        Map<String, Object> job = new HashMap<>(Map.of("farmerId", farmer, "tractorId", tractor,
                "clientId", client.getId(), "area", 2, "areaUnit", "ACRE", "ratePerAcre", 1200,
                "jobType", "Tilling", "scheduleDateTime", "2026-12-30T09:00:00", "equipmentId", tool));
        ok("POST", "/tractor/schedule", job);
        response("DELETE", "/tractor-equipment/" + tool, null);

        // A job planned before the equipment was removed still names it; a new one is refused
        JsonNode planned = response("GET", "/tractor/schedule/farmer/" + farmer, null).get(0);
        assertThat(planned.at("/equipmentId").asText()).isEqualTo(tool);
        assertThat(planned.at("/equipmentType").asText()).isEqualTo("ROTAVATOR");
        assertThat(planned.at("/equipmentName").asText()).isEqualTo("Blue one");
        assertThat(send("POST", "/tractor/schedule", job).getStatus()).isEqualTo(409);

        job.remove("equipmentId");
        ok("POST", "/tractor/schedule", job);
        assertThat(response("GET", "/tractor/schedule/farmer/" + farmer, null).get(1).at("/equipmentId").isNull())
                .isTrue();

        // Pausing is saved with its time
        String status = "/tractor/schedule/" + planned.at("/id").asLong() + "/updateStatus?status=";
        ok("PATCH", status + "IN_PROGRESS", null);
        ok("PATCH", status + "PAUSED", null);
        db.flush();
        db.clear();
        JsonNode paused = null;
        for (JsonNode one : response("GET", "/tractor/schedule/farmer/" + farmer, null)) {
            if (one.at("/id").equals(planned.at("/id"))) paused = one;
        }
        assertThat(paused).isNotNull();
        assertThat(paused.at("/status").asText()).isEqualTo("PAUSED");
        assertThat(paused.at("/elapsedSeconds").asLong()).isBetween(0L, 5L);
        assertThat(send("PATCH", status + "PENDING", null).getStatus()).isEqualTo(409);
    }

    private String add(String type, String name) throws Exception {
        Map<String, Object> body = new HashMap<>(Map.of("type", type));
        body.put("name", name);
        return response("POST", "/tractor-equipment", body).asText();
    }

    private JsonNode saveReturn(Long tractorId, String equipmentId, double amount) throws Exception {
        return ok("POST", "/tractor-activities/create", activity(tractorId, equipmentId, amount));
    }

    private Map<String, Object> activity(Long tractorId, String equipmentId, double amount) {
        Map<String, Object> body = new HashMap<>(Map.of("farmerId", farmer, "activityDate", "2026-12-20",
                "clientName", "Ramesh", "acresWorked", 2, "amountEarned", amount));
        body.put("tractorId", tractorId);
        body.put("equipmentId", equipmentId);
        return body;
    }

    private void expense(Long tractorId, String equipmentId, double cost) throws Exception {
        Map<String, Object> body = new HashMap<>(
                Map.of("farmerId", farmer, "expenseDate", "2026-12-20", "type", "Repair", "cost", cost));
        body.put("tractorId", tractorId);
        body.put("equipmentId", equipmentId);
        ok("POST", "/tractor-expenses", body);
    }

    private JsonNode response(String method, String path, Object body) throws Exception {
        return ok(method, path, body).at("/response");
    }

    private JsonNode ok(String method, String path, Object body) throws Exception {
        var response = send(method, path, body);
        assertThat(response.getStatus()).as(method + " " + path + ": " + response.getContentAsString()).isLessThan(300);
        return json.readTree(response.getContentAsString());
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
