package com.farmabook.farmAbook.tractor;

import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;
import com.farmabook.farmAbook.common.security.JwtUtil;
import com.farmabook.farmAbook.common.util.FinancialYear;
import com.farmabook.farmAbook.cultivation.entity.ParcelCropCycle;
import com.farmabook.farmAbook.cultivation.enums.Season;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.identity.service.UserService;
import com.farmabook.farmAbook.land.entity.Parcel;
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
 * Own tractors and equipment in Rent & Buy, and the rent in the returns and investments, over HTTP.
 * Needs Postgres with the files in db/ up to 2027-01-19-rent-and-buy-links.sql applied. Everything is rolled back.
 */
@SpringBootTest(properties = {"mandi.feed.api-key=", "news.feed.enabled=false", "diesel.feed.url=", "pincode.api.url="})
@AutoConfigureMockMvc
@Transactional
class MachineOfferFlowTest {

    private static final String GIDDALUR = "523357";
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Kolkata"));
    private static final LocalDate DAY = TODAY.plusDays(3);
    private static final String OFFERS = "/api/tractor-offers";
    private static final String JOBS = "/api/tractor/schedule";
    private static final String RETURNS = "/api/tractor-activities/create";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper json;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private EntityManager db;
    @Autowired private UserService userService;

    private Farmer farmer;
    private Farmer owner;
    private UUID admin;
    private Tractor tractor;
    private TractorEquipment rotavator;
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
        rotavator = new TractorEquipment();
        rotavator.setFarmer(owner);
        rotavator.setType(EquipmentType.ROTAVATOR);
        db.persist(rotavator);
        offering = offer(1);
    }

    @Test
    void aMachineIsOfferedOnce() throws Exception {
        String item = offerMachine(tractor.getId(), null);
        assertThat(ok(owner, "GET", OFFERS, null)).hasSize(1);
        assertThat(ok(owner, "GET", OFFERS, null).at("/0/itemId").asText()).isEqualTo(item);
        assertThat(ok(owner, "GET", OFFERS, null).at("/0/tractorId").asLong()).isEqualTo(tractor.getId());
        assertThat(ok(farmer, "GET", OFFERS, null)).isEmpty();
        refused(409, owner, OFFERS, machine(tractor.getId(), null, 1));
        offerMachine(null, rotavator.getId());

        ok(owner, "POST", "/api/exchange/items/" + item + "/status", Map.of("status", "CLOSED"));
        assertThat(ok(owner, "GET", OFFERS, null)).hasSize(1);
        refused(409, owner, OFFERS, machine(tractor.getId(), null, 2));
        refused(409, owner, OFFERS, machine(null, null, 1));
        refused(409, owner, OFFERS, machine(tractor.getId(), rotavator.getId(), 1));
        refused(403, farmer, OFFERS, machine(tractor.getId(), null, 1));
        refused(403, farmer, OFFERS, machine(null, rotavator.getId(), 1));
        offerMachine(tractor.getId(), null);
    }

    @Test
    void aRentedOutMachineCannotWork() throws Exception {
        String deal = rent(offerMachine(tractor.getId(), null), 3, 4);
        assertThat(free(DAY)).as("only asked").containsExactly(1, 1);
        ok(owner, "POST", JOBS, job(tractor.getId(), null, DAY));
        refused(409, owner, deal + "/accept", null);
        db.createQuery("delete from TractorSchedule").executeUpdate();
        ok(owner, "POST", deal + "/accept", null);

        assertThat(free(DAY)).containsExactly(0, 0);
        assertThat(free(DAY.plusDays(1))).containsExactly(0, 0);
        assertThat(free(DAY.plusDays(2))).containsExactly(1, 1);
        for (int day : List.of(3, 4)) {
            assertThat(send(owner, "POST", JOBS, job(tractor.getId(), null, TODAY.plusDays(day))).getStatus()).isEqualTo(409);
        }
        ok(owner, "POST", JOBS, job(tractor.getId(), null, DAY.plusDays(2)));
        Tractor second = tractor("Active");
        ok(owner, "POST", JOBS, job(second.getId(), rotavator.getId(), DAY));

        // Booked work goes to the tractor that is there
        db.createQuery("delete from TractorSchedule").executeUpdate();
        String booking = book("TRACTOR_PLOUGH", DAY, "06:00", 4);
        booking(booking, "accept", null);
        assertThat(jobOf(booking).at("/job/tractorId").asLong()).isEqualTo(second.getId());
        ok(farmer, "POST", deal + "/cancel", Map.of());
        ok(owner, "POST", JOBS, job(tractor.getId(), null, DAY));
    }

    @Test
    void rentedOutEquipmentThatIsLateIsStillAway() throws Exception {
        String deal = rent(offerMachine(null, rotavator.getId()), 0, 1);
        ok(owner, "POST", deal + "/accept", null);
        ok(owner, "POST", deal + "/hand-over", null);
        db.createNativeQuery("UPDATE exchange_deals SET from_day = from_day - 5, to_day = to_day - 5").executeUpdate();
        assertThat(send(owner, "POST", JOBS, job(tractor.getId(), rotavator.getId(), TODAY)).getStatus()).isEqualTo(409);
        ok(owner, "POST", JOBS, job(tractor.getId(), null, TODAY));
        ok(owner, "POST", deal + "/complete", Map.of("amount", 500, "paid", true));
        ok(owner, "POST", JOBS, job(tractor.getId(), rotavator.getId(), TODAY));
    }

    @Test
    void theRentIsAReturnOnce() throws Exception {
        String deal = rent(offerMachine(tractor.getId(), null), 0, 1);
        String id = deal.substring(deal.lastIndexOf('/') + 1);
        ok(owner, "POST", deal + "/accept", null);
        ok(owner, "POST", deal + "/hand-over", null);
        assertThat(rentOf(owner, id).isNull()).as("not back yet").isTrue();
        refused(404, owner, RETURNS, rentReturn(owner, id));
        ok(owner, "POST", deal + "/complete", Map.of("amount", 1000, "paid", false));
        assertThat(rentOf(farmer, id).isNull()).as("only for the owner").isTrue();
        assertThat(rentOf(owner, id).at("/tractorId").asLong()).isEqualTo(tractor.getId());
        assertThat(rentOf(owner, id).at("/returnSaved").asBoolean()).isFalse();

        assertThat(send(farmer, "POST", RETURNS, rentReturn(farmer, id)).getStatus()).isNotEqualTo(200);
        assertThat(send(owner, "POST", RETURNS, rentReturn(owner, id)).getStatus()).isEqualTo(200);
        refused(409, owner, RETURNS, rentReturn(owner, id));
        assertThat(rentOf(owner, id).at("/returnSaved").asBoolean()).isTrue();
        assertThat(paidRent(id)).isZero();
        ok(owner, "POST", deal + "/paid", null);
        assertThat(paidRent(id)).isEqualTo(1000);
    }

    @Test
    void aSoldMachineIsNoLongerUsed() throws Exception {
        for (String item : List.of(offerMachine(tractor.getId(), null), offerMachine(null, rotavator.getId()))) {
            String deal = "/api/exchange/deals/" + ok(farmer, "POST", "/api/exchange/items/" + item + "/deals",
                    Map.of("type", "SALE", "quantity", 1)).asText();
            ok(owner, "POST", deal + "/accept", null);
            ok(owner, "POST", deal + "/complete", Map.of("amount", 300000, "paid", true));
        }
        assertThat(db.find(Tractor.class, tractor.getId()).isActive()).isFalse();
        assertThat(ok(owner, "GET", "/api/tractor-equipment", null)).isEmpty();
        assertThat(ok(owner, "GET", OFFERS, null)).isEmpty();
    }

    @Test
    void aPaidRentIsTheCostOfCropsOnce() throws Exception {
        String deal = rent(offerMachine(null, rotavator.getId()), 0, 1);
        String id = deal.substring(deal.lastIndexOf('/') + 1);
        assertThat(ok(farmer, "GET", deal, null).at("/pincode").isNull()).as("not agreed yet").isTrue();
        ok(owner, "POST", deal + "/accept", null);
        assertThat(ok(farmer, "GET", deal, null).at("/pincode").asText()).isEqualTo(GIDDALUR);
        ok(owner, "POST", deal + "/hand-over", null);
        String first = sownCrop(Season.KHARIF).toString();
        String second = sownCrop(Season.RABI).toString();
        Map<String, Object> cost = Map.of("description", "Rotavator", "date", TODAY.toString(), "paid", true, "dealId", id,
                "shares", List.of(Map.of("cycleId", first, "amount", 600), Map.of("cycleId", second, "amount", 400)));
        refused(409, farmer, "/api/investments/split", cost);
        ok(owner, "POST", deal + "/complete", Map.of("amount", 1000, "paid", true));
        refused(409, owner, "/api/investments/split", cost);
        ok(farmer, "POST", "/api/investments/split", cost);
        JsonNode found = ok(farmer, "GET", "/api/investments/of-deal/" + id, null);
        assertThat(found).extracting(i -> i.at("/cycleId").asText()).containsExactly(first, second);
        assertThat(found.at("/0/dealId").asText()).isEqualTo(id);
        assertThat(ok(owner, "GET", "/api/investments/of-deal/" + id, null)).isEmpty();
        Map<String, Object> single = Map.of("cycleId", first, "dealId", id, "date", TODAY.toString());
        refused(409, farmer, "/api/investments?amount=1000", single);
        for (JsonNode i : found) ok(farmer, "DELETE", "/api/investments/" + i.at("/investmentId").asText(), null);
        ok(farmer, "POST", "/api/investments?amount=1000", single);
    }

    // Helpers ----------------------------------------------------------------------------------

    private static Map<String, Object> machine(Long tractorId, UUID equipmentId, int quantity) {
        Map<String, Object> body = new HashMap<>(Map.of("item", Map.of("kindCode", "TRACTOR", "title", "Mahindra 575",
                "condition", "GOOD", "quantity", quantity, "pincode", GIDDALUR, "place", "Near the temple",
                "rentPrice", 500, "salePrice", 300000, "negotiable", false)));
        body.put("tractorId", tractorId);
        body.put("equipmentId", equipmentId);
        return body;
    }

    private String offerMachine(Long tractorId, UUID equipmentId) throws Exception {
        return ok(owner, "POST", OFFERS, machine(tractorId, equipmentId, 1)).asText();
    }

    /** Asks for it from so many days on. Answers with the path of the deal. */
    private String rent(String item, int from, int to) throws Exception {
        return "/api/exchange/deals/" + ok(farmer, "POST", "/api/exchange/items/" + item + "/deals",
                Map.of("type", "RENT", "quantity", 1, "fromDay", TODAY.plusDays(from).toString(),
                        "toDay", TODAY.plusDays(to).toString())).asText();
    }

    private JsonNode rentOf(Farmer as, String deal) throws Exception {
        JsonNode response = ok(as, "GET", OFFERS + "/of-deal/" + deal, null);
        return response.isMissingNode() ? json.nullNode() : response;
    }

    private Map<String, Object> rentReturn(Farmer of, String deal) {
        return Map.of("tractorId", tractor.getId(), "farmerId", of.getId(), "activityDate", TODAY.toString(),
                "clientName", "Booker", "amountEarned", 1000, "dealId", deal);
    }

    private double paidRent(String deal) {
        return db.createQuery("select amountPaid from TractorActivity where dealId = :id", Double.class)
                .setParameter("id", UUID.fromString(deal)).getSingleResult();
    }

    private Map<String, Object> job(Long tractorId, UUID equipmentId, LocalDate day) {
        Long client = db.createQuery("select id from TractorClient where farmer.id = :id", Long.class)
                .setParameter("id", owner.getId()).getSingleResult();
        Map<String, Object> body = new HashMap<>(Map.of("tractorId", tractorId, "farmerId", owner.getId(),
                "clientId", client, "clientDisplayName", "Someone", "area", 2, "areaUnit", "ACRE", "ratePerAcre", 1000,
                "jobType", "Ploughing", "scheduleDateTime", day + "T09:00:00"));
        body.put("equipmentId", equipmentId);
        return body;
    }

    private void refused(int status, Farmer as, String path, Object body) throws Exception {
        assertThat(send(as, "POST", path, body).getStatus()).as(path).isEqualTo(status);
    }

    private UUID sownCrop(Season season) {
        Parcel parcel = new Parcel();
        parcel.setFarmer(db.createQuery("from Farmer where user.userId = :id", Farmer.class)
                .setParameter("id", farmer.getUser().getUserId()).getSingleResult());
        db.persist(parcel);
        ParcelCropCycle cycle = new ParcelCropCycle();
        cycle.setParcel(parcel);
        cycle.setCrop(db.createQuery("from CropMetaData", CropMetaData.class).setMaxResults(1).getSingleResult());
        cycle.setYear(FinancialYear.of(TODAY).startYear());
        cycle.setSeason(season);
        db.persist(cycle);
        db.flush();
        return cycle.getCycleId();
    }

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
