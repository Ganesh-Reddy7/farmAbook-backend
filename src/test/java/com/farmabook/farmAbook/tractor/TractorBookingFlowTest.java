package com.farmabook.farmAbook.tractor;

import com.farmabook.farmAbook.booking.entity.ServiceWork;
import com.farmabook.farmAbook.booking.repository.ServiceWorkRepository;
import com.farmabook.farmAbook.common.security.JwtUtil;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.identity.service.UserService;
import com.farmabook.farmAbook.tractor.entity.Tractor;
import com.farmabook.farmAbook.tractor.entity.TractorClient;
import com.farmabook.farmAbook.tractor.entity.TractorEquipment;
import com.farmabook.farmAbook.tractor.enums.ClientType;
import com.farmabook.farmAbook.tractor.enums.EquipmentType;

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

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * Booked tractor work and its job in the Tractor module, over HTTP.
 * Needs Postgres with the files in db/ up to 2027-01-11-tractor-service.sql applied. Everything is rolled back.
 */
@SpringBootTest(properties = {"mandi.feed.api-key=", "news.feed.enabled=false", "diesel.feed.url=", "pincode.api.url="})
@AutoConfigureMockMvc
@Transactional
class TractorBookingFlowTest {

    private static final String GIDDALUR = "523357";
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Kolkata"));
    private static final LocalDate DAY = TODAY.plusDays(3);

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper json;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private EntityManager db;
    @Autowired private UserService userService;
    @Autowired private ServiceWorkRepository workRepository;

    private Farmer farmer;
    private Farmer owner;
    private UUID admin;
    private Tractor tractor;
    private String offering;

    @BeforeEach
    void setUp() throws Exception {
        farmer = farmer("Booker", "0000000021");
        owner = farmer("Owner", "0000000022");
        admin = user("Admin", "0000000023", "ADMIN").getUserId();
        tractor = tractor("Active");
        TractorClient others = new TractorClient();
        others.setFarmer(owner);
        others.setName("Others");
        others.setClientType(ClientType.OTHERS);
        db.persist(others);
        TractorEquipment rotavator = new TractorEquipment();
        rotavator.setFarmer(owner);
        rotavator.setType(EquipmentType.ROTAVATOR);
        db.persist(rotavator);
        offering = offer(1);
    }

    @Test
    void everyWorkHasItsEquipment() {
        assertThat(workRepository.findAll().stream().map(ServiceWork::getCode).filter(c -> c.startsWith("TRACTOR")))
                .hasSize(7).allSatisfy(code ->
                        assertThat(EquipmentType.valueOf(code.substring("TRACTOR_".length()))).isNotNull());
    }

    @Test
    void anAcceptedBookingIsWorkedAndPaidAsAJob() throws Exception {
        String id = book("TRACTOR_ROTAVATOR", DAY, "06:00", 4);
        assertThat(jobOf(id).isNull()).as("only asked").isTrue();
        booking(id, "accept", null);
        JsonNode job = jobOf(id).at("/job");
        assertThat(job.at("/status").asText()).isEqualTo("PENDING");
        assertThat(job.at("/tractorId").asLong()).isEqualTo(tractor.getId());
        assertThat(job.at("/equipmentType").asText()).isEqualTo("ROTAVATOR");
        assertThat(job.at("/clientDisplayName").asText()).isEqualTo("Booker");
        assertThat(job.at("/jobType").asText()).isEqualTo("Rotavator work");
        assertThat(job.at("/scheduleDateTime").asText()).startsWith(DAY + "T06:00");
        assertThat(job.at("/areaInAcres").asDouble()).isEqualTo(4);
        assertThat(job.at("/expectedJobCost").asDouble()).isEqualTo(4000);
        assertThat(job.at("/expectedFuelLitres").asDouble()).isPositive();
        assertThat(jobOf(farmer, id).isNull()).as("only for the owner").isTrue();

        String status = "/api/tractor/schedule/" + job.at("/id").asLong() + "/updateStatus?status=";
        assertThat(send(owner, "PATCH", status + "IN_PROGRESS", null).getStatus()).as("not today").isEqualTo(409);
        assertThat(send(owner, "PATCH", status + "CANCELLED", null).getStatus()).isEqualTo(409);
        toToday(id);
        assertThat(ok(owner, "PATCH", status + "IN_PROGRESS", null).at("/status").asText()).isEqualTo("IN_PROGRESS");
        assertThat(ok(farmer, "GET", "/api/services/bookings/" + id, null).at("/booking/status").asText()).isEqualTo("STARTED");
        ok(owner, "PATCH", status + "PAUSED", null);
        ok(owner, "PATCH", status + "IN_PROGRESS", null);
        assertThat(send(owner, "PATCH", status + "COMPLETED", null).getStatus()).as("in the booking").isEqualTo(409);
        booking(id, "complete", Map.of("quantity", 5, "amount", 4800, "paid", false));
        assertThat(jobOf(id).at("/job/status").asText()).isEqualTo("COMPLETED");
        assertThat(jobOf(id).at("/returnSaved").asBoolean()).isFalse();

        assertThat(send(farmer, "POST", "/api/tractor-activities/create", earnings(farmer, id)).getStatus()).isNotEqualTo(200);
        assertThat(send(owner, "POST", "/api/tractor-activities/create", earnings(owner, id)).getStatus()).isEqualTo(200);
        assertThat(send(owner, "POST", "/api/tractor-activities/create", earnings(owner, id)).getStatus()).as("twice").isEqualTo(409);
        assertThat(jobOf(id).at("/returnSaved").asBoolean()).isTrue();
        assertThat(paid(id)).isZero();
        booking(id, "paid", null);
        assertThat(paid(id)).isEqualTo(4800);
    }

    @Test
    void whatWasPaidAtTheEndIsPaidInTheReturn() throws Exception {
        String id = book("TRACTOR_HARVESTER", DAY, "06:00", 2);
        booking(id, "accept", null);
        assertThat(jobOf(id).at("/job/areaInAcres").asDouble()).as("by the hour").isZero();
        assertThat(jobOf(id).at("/job/expectedFuelLitres").isNull()).isTrue();
        toToday(id);
        booking(id, "start", null);
        assertThat(jobOf(id).at("/job/status").asText()).isEqualTo("IN_PROGRESS");
        booking(id, "complete", Map.of("quantity", 2, "amount", 4800, "paid", true));
        assertThat(send(owner, "POST", "/api/tractor-activities/create", earnings(owner, id)).getStatus()).isEqualTo(200);
        assertThat(paid(id)).isEqualTo(4800);
    }

    @Test
    void theJobFollowsAMovedAndACancelledBooking() throws Exception {
        String id = book("TRACTOR_PLOUGH", DAY, "06:00", 4);
        booking(id, "accept", null);
        long job = jobOf(id).at("/job/id").asLong();
        ok(farmer, "POST", "/api/services/bookings/" + id + "/move", Map.of("day", DAY.plusDays(1).toString(), "start", "10:00"));
        assertThat(jobOf(id).at("/job/status").asText()).isEqualTo("CANCELLED");
        booking(id, "accept", null);
        assertThat(jobOf(id).at("/job/id").asLong()).isEqualTo(job);
        assertThat(jobOf(id).at("/job/status").asText()).isEqualTo("PENDING");
        assertThat(jobOf(id).at("/job/scheduleDateTime").asText()).startsWith(DAY.plusDays(1) + "T10:00");
        ok(farmer, "POST", "/api/services/bookings/" + id + "/cancel", Map.of("reason", "PLAN_CHANGED"));
        assertThat(jobOf(id).at("/job/status").asText()).isEqualTo("CANCELLED");
    }

    @Test
    void plannedJobsTakeTheirTime() throws Exception {
        assertThat(free(DAY)).containsExactly(1, 1);
        plan(tractor, DAY + "T09:00:00", 2); // about two hours, so into the second time
        assertThat(free(DAY)).containsExactly(0, 0);
        assertThat(free(DAY.plusDays(1))).containsExactly(1, 1);
        assertThat(send(farmer, "POST", "/api/services/bookings", wish("TRACTOR_PLOUGH", DAY, "06:00", 4)).getStatus())
                .isEqualTo(409);

        // Another tractor can do it, one in repair cannot
        tractor("Maintenance");
        assertThat(free(DAY)).containsExactly(0, 0);
        Tractor second = tractor("Active");
        assertThat(free(DAY)).containsExactly(1, 1);
        String id = book("TRACTOR_PLOUGH", DAY, "06:00", 4);
        booking(id, "accept", null);
        assertThat(jobOf(id).at("/job/tractorId").asLong()).as("the free one").isEqualTo(second.getId());
        assertThat(free(DAY)).as("a booking and its job count once").containsExactly(0, 1);
    }

    @Test
    void aProviderWithoutTractorsHereHasNoJobs() throws Exception {
        db.createQuery("delete from Tractor where farmer.id = :id").setParameter("id", owner.getId()).executeUpdate();
        assertThat(free(DAY)).containsExactly(1, 1);
        String id = book("TRACTOR_PLOUGH", DAY, "06:00", 4);
        booking(id, "accept", null);
        assertThat(jobOf(id).isNull()).isTrue();
        toToday(id);
        booking(id, "complete", Map.of("quantity", 4, "amount", 4000, "paid", true));
    }

    @Test
    void aSavedClientIsFoundByThePhone() throws Exception {
        TractorClient known = new TractorClient();
        known.setFarmer(owner);
        known.setName("My neighbour");
        known.setPhone("0000000021");
        known.setClientType(ClientType.NORMAL);
        db.persist(known);
        String id = book("TRACTOR_PLOUGH", DAY, "06:00", 4);
        booking(id, "accept", null);
        assertThat(jobOf(id).at("/job/clientId").asLong()).isEqualTo(known.getId());
        assertThat(jobOf(id).at("/job/clientDisplayName").asText()).isEqualTo("My neighbour");
    }

    // Helpers ----------------------------------------------------------------------------------

    private User user(String name, String phone, String role) {
        User u = new User();
        u.setUsername(name);
        u.setPhone(phone);
        u.setEmail(name.toLowerCase() + "@tractor.test");
        u.setPassword("-");
        db.persist(u);
        userService.assignRole(u, role);
        return u;
    }

    private Farmer farmer(String name, String phone) {
        Farmer f = new Farmer();
        f.setUser(user(name, phone, "FARMER"));
        f.setName(name);
        db.persist(f);
        return f;
    }

    private Tractor tractor(String status) {
        Tractor t = new Tractor();
        t.setFarmer(owner);
        t.setModel("575");
        t.setStatus(status);
        db.persist(t);
        return t;
    }

    /** Every day 6 to 10 and 10 to 14, everything for 1000. */
    private String offer(int machines) throws Exception {
        ok(owner, "PUT", "/api/services/mine",
                Map.of("name", "Owner", "phone", "9000000001", "pincode", GIDDALUR, "radiusKm", 30));
        List<Map<String, Object>> slots = new ArrayList<>();
        for (int day = 1; day <= 7; day++) {
            slots.add(Map.of("weekday", day, "start", "06:00", "end", "10:00"));
            slots.add(Map.of("weekday", day, "start", "10:00", "end", "14:00"));
        }
        String id = ok(owner, "PUT", "/api/services/mine/TRACTOR", Map.of("licenceNumber", "AP27X1", "machines", machines,
                "slots", slots, "document", "iVBORw0KGgo=",
                "prices", List.of(price("PLOUGH"), price("ROTAVATOR"), price("HARVESTER")))).at("/offerings/0/id").asText();
        ok(admin, "POST", "/api/services/admin/offerings/" + id + "/decision", Map.of("status", "APPROVED"));
        return id;
    }

    private static Map<String, Object> price(String equipment) {
        return Map.of("workCode", "TRACTOR_" + equipment, "price", 1000);
    }

    private Map<String, Object> wish(String work, LocalDate day, String start, int quantity) {
        return Map.of("offeringId", offering, "workCode", work, "quantity", quantity, "day", day.toString(),
                "start", start, "pincode", GIDDALUR, "place", "Near the temple");
    }

    private String book(String work, LocalDate day, String start, int quantity) throws Exception {
        return ok(farmer, "POST", "/api/services/bookings", wish(work, day, start, quantity)).asText();
    }

    private void booking(String id, String step, Object body) throws Exception {
        ok(owner, "POST", "/api/services/bookings/" + id + "/" + step, body);
    }

    private JsonNode jobOf(String booking) throws Exception {
        return jobOf(owner, booking);
    }

    private JsonNode jobOf(Farmer as, String booking) throws Exception {
        JsonNode response = ok(as, "GET", "/api/tractor/schedule/booking/" + booking, null);
        return response.isMissingNode() ? json.nullNode() : response;
    }

    private void plan(Tractor with, String time, int acres) throws Exception {
        Long client = db.createQuery("select id from TractorClient where farmer.id = :id", Long.class)
                .setParameter("id", owner.getId()).getSingleResult();
        ok(owner, "POST", "/api/tractor/schedule", Map.of("tractorId", with.getId(), "farmerId", owner.getId(),
                "clientId", client, "clientDisplayName", "Someone", "area", acres, "areaUnit", "ACRE", "ratePerAcre", 1000,
                "jobType", "Ploughing", "scheduleDateTime", time));
    }

    private List<Integer> free(LocalDate day) throws Exception {
        for (JsonNode d : ok(farmer, "GET", "/api/services/offerings/" + offering + "/slots", null)) {
            if (d.at("/day").asText().equals(day.toString())) {
                List<Integer> free = new ArrayList<>();
                d.at("/slots").forEach(slot -> free.add(slot.at("/free").asInt()));
                return free;
            }
        }
        throw new AssertionError("No times on " + day);
    }

    private Map<String, Object> earnings(Farmer of, String booking) {
        Map<String, Object> body = new HashMap<>(Map.of("tractorId", tractor.getId(), "farmerId", of.getId(),
                "activityDate", TODAY.toString(), "startTime", "06:00:00", "endTime", "10:00:00", "clientName", "Booker",
                "acresWorked", 5, "amountEarned", 4800, "bookingId", booking));
        if (of != owner) body.remove("tractorId");
        return body;
    }

    private double paid(String booking) {
        return db.createQuery("select amountPaid from TractorActivity where bookingId = :id", Double.class)
                .setParameter("id", UUID.fromString(booking)).getSingleResult();
    }

    private void toToday(String booking) {
        db.createNativeQuery("UPDATE service_bookings SET day = :day WHERE id = :id")
                .setParameter("day", TODAY).setParameter("id", UUID.fromString(booking)).executeUpdate();
        db.clear();
    }

    private JsonNode ok(Object as, String method, String path, Object body) throws Exception {
        MockHttpServletResponse response = send(as, method, path, body);
        assertThat(response.getStatus()).as(method + " " + path + " " + response.getContentAsString()).isIn(200, 201);
        return json.readTree(response.getContentAsString()).at("/response");
    }

    private MockHttpServletResponse send(Object as, String method, String path, Object body) throws Exception {
        db.flush();
        UUID id = as instanceof Farmer f ? f.getUser().getUserId() : (UUID) as;
        var request = request(HttpMethod.valueOf(method), path).contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + jwtUtil.generateToken(id.toString(),
                        Set.of(id.equals(admin) ? "ADMIN" : "FARMER"), 5));
        if (body != null) request.content(json.writeValueAsString(body));
        MockHttpServletResponse response = mockMvc.perform(request).andReturn().getResponse();
        db.flush();
        db.clear();
        return response;
    }
}
