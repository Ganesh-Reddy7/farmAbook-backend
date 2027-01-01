package com.farmabook.farmAbook.storage;

import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;
import com.farmabook.farmAbook.common.security.JwtUtil;
import com.farmabook.farmAbook.common.util.FinancialYear;
import com.farmabook.farmAbook.cultivation.entity.ParcelCropCycle;
import com.farmabook.farmAbook.cultivation.enums.Season;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.identity.service.UserService;
import com.farmabook.farmAbook.land.entity.Parcel;
import com.farmabook.farmAbook.storage.service.StorageBookingService;
import com.farmabook.farmAbook.storage.service.StorageJob;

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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * Cold storages and warehouses from the approval to the rating, over HTTP.
 * Needs Postgres with the files in db/ up to 2027-01-20-storage.sql applied. Everything is rolled back.
 */
@SpringBootTest(properties = {"mandi.feed.api-key=", "news.feed.enabled=false", "diesel.feed.url=", "pincode.api.url="})
@AutoConfigureMockMvc
@Transactional
class StorageFlowTest {

    private static final String GIDDALUR = "523357";
    private static final String KOMAROLU = "523373"; // about 20 km from there
    private static final String DELHI = "110001";
    private static final String PICTURE = "iVBORw0KGgo=";
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Kolkata"));

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper json;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private EntityManager db;
    @Autowired private UserService userService;
    @Autowired private StorageJob job;
    @Autowired private StorageBookingService bookingService;

    private UUID owner;
    private UUID farmer;
    private UUID other;
    private UUID admin;

    @BeforeEach
    void setUp() {
        owner = user("Owner", "0000000031", "BUYER");
        farmer = farmer("Farmer", "0000000032");
        other = farmer("Other", "0000000033");
        admin = user("Admin", "0000000034", "ADMIN");
        db.flush();
    }

    /** A cold storage of 100 quintals at 10 a month and 5 for the handling. */
    private static Map<String, Object> coldStorage() {
        Map<String, Object> s = new HashMap<>(Map.of("typeCode", "COLD", "name", "Test cold storage xq", "phone", "9876543210",
                "goods", "Chilli, potatoes", "pincode", GIDDALUR, "place", "Main road", "capacity", 100, "price", 10,
                "handling", 5, "minMonths", 1));
        s.putAll(Map.of("temperatureLow", 2, "temperatureHigh", 8, "insured", true, "givesReceipt", false,
                "opensAt", "08:00", "closesAt", "18:00", "licenceNumber", "CS-1", "document", PICTURE));
        return s;
    }

    private String approved(Map<String, Object> storage) throws Exception {
        String id = ok(owner, "POST", "", storage).asText();
        ok(admin, "POST", "/admin/storages/" + id + "/decision", Map.of("status", "APPROVED"));
        return id;
    }

    private JsonNode find(String more) throws Exception {
        return ok(farmer, "GET", "?pincode=" + KOMAROLU + "&radius=50&text=xq" + more, null).at("/items");
    }

    private static Map<String, Object> space(int quantity, int fromDay, int months) {
        return Map.of("goods", "Dry chilli", "quantity", quantity, "bags", quantity * 2,
                "fromDay", TODAY.plusDays(fromDay).toString(), "months", months);
    }

    private String ask(UUID as, String storage, Map<String, Object> space) throws Exception {
        return ok(as, "POST", "/" + storage + "/bookings", space).asText();
    }

    private void step(UUID as, String booking, String step, Object body) throws Exception {
        ok(as, "POST", "/bookings/" + booking + "/" + step, body);
    }

    private JsonNode booking(UUID as, String id) throws Exception {
        return ok(as, "GET", "/bookings/" + id, null);
    }

    private int free(String storage, int fromDay, int months) throws Exception {
        return ok(farmer, "GET", "/" + storage + "/free?from=" + TODAY.plusDays(fromDay) + "&months=" + months, null).asInt();
    }

    private void set(String booking, String field, Object value) {
        db.createQuery("update StorageBooking set " + field + " = :value where id = :id").setParameter("value", value)
                .setParameter("id", UUID.fromString(booking)).executeUpdate();
        db.clear();
    }

    @Test
    void farmersSeeAStorageOnlyOnceItIsApproved() throws Exception {
        refused(409, owner, "POST", "", with(coldStorage(), "document", null));
        refused(409, owner, "POST", "", with(coldStorage(), "temperatureLow", null));
        refused(409, owner, "POST", "", with(coldStorage(), "closesAt", "07:00"));
        refused(400, owner, "POST", "", with(coldStorage(), "phone", "12"));
        String id = ok(owner, "POST", "", coldStorage()).asText();
        assertThat(userService.getMyAccount(owner).toString()).contains("STORAGE_OWNER");
        assertThat(find("")).isEmpty();
        refused(404, farmer, "GET", "/" + id, null);
        refused(403, farmer, "GET", "/admin/storages", null);
        assertThat(ok(admin, "GET", "/summary", null).at("/toReview").asInt()).isPositive();
        assertThat(ok(admin, "GET", "/admin/storages/" + id + "/document", null).at("/image").asText()).isEqualTo(PICTURE);
        String decision = "/admin/storages/" + id + "/decision";
        refused(409, admin, "POST", decision, Map.of("status", "REJECTED"));
        ok(admin, "POST", decision, Map.of("status", "REJECTED", "note", "Not readable"));
        assertThat(ok(owner, "GET", "/" + id, null).at("/statusNote").asText()).isEqualTo("Not readable");
        refused(404, admin, "GET", "/admin/storages/" + id + "/document", null);

        ok(owner, "PUT", "/" + id, coldStorage());
        ok(admin, "POST", decision, Map.of("status", "APPROVED"));
        JsonNode found = find("");
        assertThat(found).hasSize(1);
        assertThat(found.at("/0/distanceKm").asInt()).isBetween(10, 30);
        assertThat(found.at("/0/free").asInt()).isEqualTo(100);
        assertThat(ok(farmer, "GET", "/" + id, null).at("/licenceNumber").isNull()).isTrue();
        assertThat(ok(farmer, "GET", "?pincode=" + DELHI + "&text=xq", null).at("/items")).isEmpty();
        assertThat(notices(owner)).contains("STORAGE_REJECTED", "STORAGE_APPROVED");

        ok(owner, "PUT", "/" + id, with(with(coldStorage(), "price", 12), "document", null));
        assertThat(find("&type=COLD").at("/0/price").asInt()).as("another price needs no check").isEqualTo(12);
        assertThat(find("&type=WAREHOUSE")).isEmpty();
        ok(owner, "POST", "/" + id + "/open", Map.of("open", false));
        assertThat(find("")).isEmpty();
        ok(owner, "POST", "/" + id + "/open", Map.of("open", true));
        ok(owner, "PUT", "/" + id, with(coldStorage(), "licenceNumber", "CS-2"));
        assertThat(find("")).as("another licence").isEmpty();
        refused(404, farmer, "PUT", "/" + id, coldStorage());
    }

    @Test
    void photosAreForEverybodyWhoSeesTheStorage() throws Exception {
        String id = approved(coldStorage());
        String photo = ok(owner, "POST", "/" + id + "/photos", Map.of("image", PICTURE)).asText();
        assertThat(find("").at("/0/photoId").asText()).isEqualTo(photo);
        assertThat(ok(farmer, "GET", "/photos/" + photo, null).at("/image").asText()).isEqualTo(PICTURE);
        refused(404, farmer, "DELETE", "/" + id + "/photos/" + photo, null);
        ok(owner, "DELETE", "/" + id + "/photos/" + photo, null);
        assertThat(find("").at("/0/photoId").isNull()).isTrue();
    }

    @Test
    void goodsAreStoredTakenOutInPartsAndPaid() throws Exception {
        String storage = approved(coldStorage());
        refused(409, farmer, "POST", "/" + storage + "/bookings", space(101, 1, 2));
        refused(409, farmer, "POST", "/" + storage + "/bookings", space(10, -1, 2));
        refused(404, owner, "POST", "/" + storage + "/bookings", space(10, 1, 2)); // no farmer
        String id = ask(farmer, storage, space(60, 1, 2));
        JsonNode b = booking(farmer, id);
        assertThat(b.at("/booking/amount").asInt()).isEqualTo(60 * (2 * 10 + 5));
        assertThat(b.at("/booking/toDay").asText()).isEqualTo(TODAY.plusDays(1).plusMonths(2).minusDays(1).toString());
        assertThat(b.at("/booking/phone").asText()).as("the farmer goes there").isEqualTo("9876543210");
        assertThat(booking(owner, id).at("/booking/phone").asText()).isEqualTo("0000000032");
        refused(404, other, "GET", "/bookings/" + id, null);
        assertThat(free(storage, 1, 2)).as("a request takes no space").isEqualTo(100);
        refused(404, farmer, "POST", "/bookings/" + id + "/accept", null);
        step(owner, id, "accept", null);
        assertThat(free(storage, 1, 2)).isEqualTo(40);
        assertThat(find("&quantity=50&months=2")).isEmpty();
        assertThat(find("&quantity=40&months=2")).hasSize(1);

        String second = ask(other, storage, space(40, 1, 1));
        refused(409, other, "POST", "/" + storage + "/bookings", space(41, 1, 1));
        refused(409, owner, "PUT", "/" + storage, with(with(coldStorage(), "capacity", 59), "document", null));

        step(owner, id, "store", Map.of("quantity", 58.5, "bags", 118, "lot", "Room 2"));
        assertThat(booking(farmer, id).at("/booking/fromDay").asText()).as("from today").isEqualTo(TODAY.toString());
        assertThat(booking(farmer, id).at("/lot").asText()).isEqualTo("Room 2");
        refused(409, farmer, "POST", "/bookings/" + id + "/cancel", Map.of());
        refused(409, owner, "POST", "/bookings/" + id + "/take-out", Map.of("quantity", 58.5));
        step(owner, id, "take-out", Map.of("quantity", 8.5));
        assertThat(booking(farmer, id).at("/booking/remaining").asInt()).isEqualTo(50);
        assertThat(free(storage, 0, 1)).isEqualTo(50);
        refused(409, owner, "POST", "/bookings/" + id + "/paid", null);
        assertThat(booking(owner, id).at("/due").asDouble()).isEqualTo(58.5 * 25);

        Map<String, Object> cost = Map.of("cycleId", sownCrop(farmer), "storageBookingId", id, "date", TODAY.toString());
        refused(409, farmer, "POST", "/api/investments?amount=1400", cost);
        step(owner, id, "complete", Map.of("amount", 1400, "paid", false));
        assertThat(free(storage, 0, 1)).isEqualTo(100);
        assertThat(booking(farmer, id).at("/withdrawals")).hasSize(2);
        step(owner, id, "paid", null);
        refused(409, owner, "POST", "/bookings/" + id + "/paid", null);
        step(farmer, id, "rating", Map.of("stars", 4, "comment", "Clean"));
        refused(409, farmer, "POST", "/bookings/" + id + "/rating", Map.of("stars", 4));
        assertThat(find("&sort=BEST_RATED").at("/0/rating").asInt()).isEqualTo(4);
        assertThat(booking(farmer, id).at("/steps").findValuesAsText("type"))
                .containsExactly("REQUESTED", "ACCEPTED", "STORED", "TAKEN_OUT", "COMPLETED", "PAID");

        ok(farmer, "POST", "/api/investments?amount=1400", cost);
        refused(409, farmer, "POST", "/api/investments?amount=1400", cost);
        assertThat(ok(farmer, "GET", "/api/investments/of-storage/" + id, null)).hasSize(1);
        assertThat(ok(other, "GET", "/api/investments/of-storage/" + id, null)).isEmpty();

        step(owner, second, "decline", Map.of("note", "Full"));
        assertThat(booking(other, second).at("/reasonNote").asText()).isEqualTo("Full");
    }

    @Test
    void farmersCanStayLongerWhenThereIsSpace() throws Exception {
        String storage = approved(coldStorage());
        String id = ask(farmer, storage, space(60, 0, 1));
        step(owner, id, "accept", null);
        refused(409, farmer, "POST", "/bookings/" + id + "/longer", Map.of("months", 1));
        step(owner, id, "store", Map.of("quantity", 60));
        // Somebody else needs the space three months later
        String later = ask(other, storage, space(50, 95, 1));
        step(owner, later, "accept", null);
        refused(409, farmer, "POST", "/bookings/" + id + "/longer", Map.of("months", 5));
        step(farmer, id, "longer", Map.of("months", 1));
        refused(409, farmer, "POST", "/bookings/" + id + "/longer", Map.of("months", 1));
        assertThat(ok(owner, "GET", "/summary", null).at("/toAnswer").asInt()).isEqualTo(1);
        step(owner, id, "longer/answer", Map.of("accept", true));
        assertThat(booking(farmer, id).at("/booking/months").asInt()).isEqualTo(2);
        assertThat(booking(farmer, id).at("/booking/amount").asInt()).isEqualTo(60 * 25);
        step(farmer, id, "longer", Map.of("months", 1));
        step(owner, id, "longer/answer", Map.of("accept", false));
        assertThat(booking(farmer, id).at("/booking/months").asInt()).isEqualTo(2);
        assertThat(notices(farmer)).contains("EXTENDED", "EXTENSION_DECLINED");
    }

    @Test
    void lateGoodsStillTakeSpaceAndCostEveryMonthBegun() throws Exception {
        String storage = approved(coldStorage());
        String id = ask(farmer, storage, space(60, 0, 1));
        step(owner, id, "accept", null);
        step(owner, id, "store", Map.of("quantity", 60));
        set(id, "fromDay", TODAY.minusMonths(2));
        set(id, "toDay", TODAY.minusMonths(1).minusDays(1));
        assertThat(free(storage, 0, 1)).isEqualTo(40);
        assertThat(booking(owner, id).at("/due").asInt()).as("three months").isEqualTo(60 * 35);
    }

    @Test
    void theJobClosesWhatNobodyAnsweredOrBrought() throws Exception {
        String storage = approved(coldStorage());
        String asked = ask(farmer, storage, space(10, 1, 1));
        String agreed = ask(other, storage, space(10, 0, 1));
        step(owner, agreed, "accept", null);
        job.run();
        db.clear();
        assertThat(booking(farmer, asked).at("/booking/status").asText()).isEqualTo("REQUESTED");
        set(asked, "answerBy", TODAY.minusDays(1).atStartOfDay());
        set(agreed, "fromDay", TODAY.minusDays(20));
        job.run();
        db.flush();
        db.clear();
        assertThat(booking(farmer, asked).at("/booking/status").asText()).isEqualTo("EXPIRED");
        assertThat(booking(other, agreed).at("/booking/status").asText()).isEqualTo("EXPIRED");
        assertThat(notices(owner)).contains("EXPIRED");
    }

    @Test
    void bothSidesAreRemindedOnceBeforeAndAfterTheEnd() throws Exception {
        String storage = approved(coldStorage());
        String id = ask(farmer, storage, space(10, 0, 1));
        step(owner, id, "accept", null);
        step(owner, id, "store", Map.of("quantity", 10));
        UUID booking = UUID.fromString(id);
        bookingService.remind(booking);
        db.flush();
        assertThat(notices(farmer)).doesNotContain("DUE");
        set(id, "toDay", TODAY.plusDays(3));
        remindTwice(booking);
        assertThat(notices(farmer).split("DUE")).hasSize(2);
        set(id, "fromDay", TODAY.minusDays(30));
        set(id, "toDay", TODAY.minusDays(1));
        remindTwice(booking);
        assertThat(notices(farmer).split("LATE")).hasSize(2);
        assertThat(notices(owner)).contains("DUE", "LATE");
    }

    private void remindTwice(UUID booking) {
        for (int i = 0; i < 2; i++) {
            bookingService.remind(booking);
            db.flush();
        }
    }

    @Test
    void phonesAskForNewNotices() throws Exception {
        String until = ok(owner, "GET", "/notices/new", null).at("/until").asText();
        ask(farmer, approved(coldStorage()), space(10, 1, 1));
        JsonNode news = ok(owner, "GET", "/notices/new?since=" + until, null);
        assertThat(news.at("/count").asInt()).isEqualTo(2);
        assertThat(news.at("/newest/side").asText()).isEqualTo("OWNER");
        ok(owner, "POST", "/notices/read", null);
        assertThat(ok(owner, "GET", "/notices/new?since=" + until, null).at("/count").asInt()).isZero();
        assertThat(ok(owner, "GET", "/bookings?side=OWNER&status=REQUESTED", null).at("/items")).hasSize(1);
        assertThat(ok(farmer, "GET", "/bookings?side=FARMER", null).at("/items")).hasSize(1);
    }

    // Helpers ----------------------------------------------------------------------------------

    private UUID farmer(String name, String phone) {
        UUID id = user(name, phone, "FARMER");
        Farmer farmer = new Farmer();
        farmer.setUser(db.createQuery("from User where userId = :id", User.class).setParameter("id", id).getSingleResult());
        farmer.setName(name);
        db.persist(farmer);
        return id;
    }

    private UUID user(String name, String phone, String role) {
        User u = new User();
        u.setUsername(name);
        u.setPhone(phone);
        u.setEmail(name.toLowerCase() + "@storage.test");
        u.setPassword("-");
        db.persist(u);
        userService.assignRole(u, role);
        return u.getUserId();
    }

    private UUID sownCrop(UUID farmer) {
        Parcel parcel = new Parcel();
        parcel.setFarmer(db.createQuery("from Farmer where user.userId = :id", Farmer.class)
                .setParameter("id", farmer).getSingleResult());
        db.persist(parcel);
        ParcelCropCycle cycle = new ParcelCropCycle();
        cycle.setParcel(parcel);
        cycle.setCrop(db.createQuery("from CropMetaData", CropMetaData.class).setMaxResults(1).getSingleResult());
        cycle.setYear(FinancialYear.of(TODAY).startYear());
        cycle.setSeason(Season.KHARIF);
        db.persist(cycle);
        return cycle.getCycleId();
    }

    private static Map<String, Object> with(Map<String, Object> map, String key, Object value) {
        Map<String, Object> copy = new HashMap<>(map);
        copy.put(key, value);
        return copy;
    }

    private String notices(UUID as) throws Exception {
        return ok(as, "GET", "/notices", null).at("/items").findValuesAsText("type").toString();
    }

    private void refused(int status, UUID as, String method, String path, Object body) throws Exception {
        assertThat(send(as, method, path, body).getStatus()).as(method + " " + path).isEqualTo(status);
    }

    private JsonNode ok(UUID as, String method, String path, Object body) throws Exception {
        MockHttpServletResponse response = send(as, method, path, body);
        assertThat(response.getStatus()).as(method + " " + path + " " + response.getContentAsString()).isIn(200, 201);
        return json.readTree(response.getContentAsString()).at("/response");
    }

    /** Paths that begin with /api are taken as they are. */
    private MockHttpServletResponse send(UUID as, String method, String path, Object body) throws Exception {
        db.flush();
        var request = request(HttpMethod.valueOf(method), path.startsWith("/api") ? path : "/api/storage" + path)
                .header("Authorization", "Bearer " + jwtUtil.generateToken(as.toString(),
                        Set.of(as.equals(admin) ? "ADMIN" : "FARMER"), 5))
                .contentType(MediaType.APPLICATION_JSON);
        if (body != null) request.content(json.writeValueAsString(body));
        MockHttpServletResponse response = mockMvc.perform(request).andReturn().getResponse();
        db.flush();
        db.clear();
        return response;
    }
}
