package com.farmabook.farmAbook.exchange;

import com.farmabook.farmAbook.common.security.JwtUtil;
import com.farmabook.farmAbook.exchange.repository.ExchangeDealRepository;
import com.farmabook.farmAbook.exchange.service.DealService;
import com.farmabook.farmAbook.exchange.service.ExchangeJob;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.identity.service.UserService;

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
 * Rent & Buy from the offer to the rating, over HTTP.
 * Needs Postgres with the files in db/ up to 2027-01-18-rent-and-buy.sql applied. Everything is rolled back.
 */
@SpringBootTest(properties = {"mandi.feed.api-key=", "news.feed.enabled=false", "diesel.feed.url=", "pincode.api.url="})
@AutoConfigureMockMvc
@Transactional
class ExchangeFlowTest {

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
    @Autowired private ExchangeJob job;
    @Autowired private DealService dealService;
    @Autowired private ExchangeDealRepository dealRepository;

    private UUID owner;
    private UUID taker;
    private UUID other;
    private UUID admin;

    @BeforeEach
    void setUp() {
        owner = farmer("Owner", "0000000021");
        taker = farmer("Taker", "0000000022");
        other = farmer("Other", "0000000023");
        admin = user("Admin", "0000000024", "ADMIN");
        db.flush();
    }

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
        u.setEmail(name.toLowerCase() + "@exchange.test");
        u.setPassword("-");
        db.persist(u);
        userService.assignRole(u, role);
        return u.getUserId();
    }

    /** Twenty pipes at 5 a day with a deposit of 50, or for 400 each. */
    private static Map<String, Object> pipes() {
        return new HashMap<>(Map.of("kindCode", "PIPES", "title", "Sprinkler pipes xq", "condition", "GOOD", "quantity", 20,
                "pincode", GIDDALUR, "place", "Near the temple", "rentPrice", 5, "deposit", 50, "salePrice", 400,
                "negotiable", true));
    }

    private static Map<String, Object> with(Map<String, Object> map, String key, Object value) {
        Map<String, Object> copy = new HashMap<>(map);
        copy.put(key, value);
        return copy;
    }

    private String offer(Map<String, Object> item) throws Exception {
        return ok(owner, "POST", "/items", item).asText();
    }

    private static Map<String, Object> rent(int quantity, int from, int to) {
        return Map.of("type", "RENT", "quantity", quantity,
                "fromDay", TODAY.plusDays(from).toString(), "toDay", TODAY.plusDays(to).toString());
    }

    private static Map<String, Object> buy(int quantity) {
        return Map.of("type", "SALE", "quantity", quantity);
    }

    private String ask(UUID as, String item, Map<String, Object> deal) throws Exception {
        return ok(as, "POST", "/items/" + item + "/deals", deal).asText();
    }

    private void step(UUID as, String deal, String step, Object body) throws Exception {
        ok(as, "POST", "/deals/" + deal + "/" + step, body);
    }

    private JsonNode deal(UUID as, String id) throws Exception {
        return ok(as, "GET", "/deals/" + id, null);
    }

    private String status(String deal) throws Exception {
        return deal(taker, deal).at("/deal/status").asText();
    }

    private int free(String item, int day) throws Exception {
        return ok(taker, "GET", "/items/" + item + "/days", null).at("/" + day + "/free").asInt();
    }

    private JsonNode find(UUID as, String more) throws Exception {
        return ok(as, "GET", "/items?text=pipes xq&pincode=" + KOMAROLU + more, null).at("/items");
    }

    private List<String> notices(UUID as) throws Exception {
        return ok(as, "GET", "/notices", null).at("/items").findValuesAsText("type");
    }

    private void sql(String sql, String id) {
        db.createNativeQuery(sql).setParameter("id", UUID.fromString(id)).executeUpdate();
        db.clear();
    }

    // Offering and finding ---------------------------------------------------------------------

    @Test
    void othersFindAnItemNearThem() throws Exception {
        String id = offer(pipes());

        JsonNode found = find(taker, "");
        assertThat(found).hasSize(1);
        assertThat(found.at("/0/distanceKm").asInt()).isBetween(10, 35);
        assertThat(found.at("/0/kindName").asText()).isEqualTo("Pipes and irrigation");
        assertThat(find(owner, "")).isEmpty();
        assertThat(find(taker, "&radius=5")).isEmpty();
        assertThat(find(taker, "&kind=MOTOR")).isEmpty();
        assertThat(find(taker, "&kind=PIPES&type=RENT&sort=CHEAPEST")).hasSize(1);
        assertThat(ok(taker, "GET", "/items?text=pipes xq&radius=500&pincode=" + DELHI, null).at("/items")).isEmpty();

        ok(owner, "PUT", "/items/" + id, withoutRent());
        assertThat(find(taker, "&type=RENT")).isEmpty();
        assertThat(find(taker, "&type=SALE&sort=NEWEST")).hasSize(1);
    }

    private static Map<String, Object> withoutRent() {
        Map<String, Object> item = pipes();
        item.remove("rentPrice");
        return item;
    }

    @Test
    void whereExactlyItIsStaysHiddenUntilTheOwnerAgrees() throws Exception {
        String item = offer(pipes());
        assertThat(ok(taker, "GET", "/items/" + item, null).toString()).doesNotContain("temple", "0000000021");
        assertThat(ok(owner, "GET", "/items/" + item, null).at("/place").asText()).isEqualTo("Near the temple");

        String deal = ask(taker, item, rent(5, 1, 2));
        assertThat(deal(taker, deal).toString()).doesNotContain("temple", "0000000021");
        assertThat(deal(owner, deal).toString()).doesNotContain("0000000022");

        step(owner, deal, "accept", null);
        assertThat(deal(taker, deal).at("/deal/phone").asText()).isEqualTo("0000000021");
        assertThat(deal(taker, deal).at("/place").asText()).isEqualTo("Near the temple");
        assertThat(deal(owner, deal).at("/deal/phone").asText()).isEqualTo("0000000022");
    }

    @Test
    void wrongItemsAreRefused() throws Exception {
        Map<String, Object> free = withoutRent();
        free.remove("salePrice");
        refused(409, owner, "POST", "/items", free);
        refused(400, owner, "POST", "/items", with(pipes(), "quantity", 0));
        refused(400, owner, "POST", "/items", with(pipes(), "pincode", "12"));
        refused(404, owner, "POST", "/items", with(pipes(), "kindCode", "CROPS"));
        refused(409, owner, "POST", "/items", with(pipes(), "boughtYear", TODAY.getYear() + 1));
        assertThat(send(admin, "POST", "/items", pipes()).getStatus()).isGreaterThanOrEqualTo(400);
    }

    @Test
    void anItemHasUpToFivePhotos() throws Exception {
        String item = offer(pipes());
        refused(409, owner, "POST", "/items/" + item + "/photos", Map.of("image", "bm8="));
        refused(404, taker, "POST", "/items/" + item + "/photos", Map.of("image", PICTURE));
        String first = ok(owner, "POST", "/items/" + item + "/photos", Map.of("image", PICTURE)).asText();
        for (int i = 0; i < 4; i++) ok(owner, "POST", "/items/" + item + "/photos", Map.of("image", PICTURE));
        refused(409, owner, "POST", "/items/" + item + "/photos", Map.of("image", PICTURE));

        assertThat(find(taker, "").at("/0/photoId").asText()).isEqualTo(first);
        assertThat(ok(taker, "GET", "/photos/" + first, null).at("/image").asText()).isEqualTo(PICTURE);
        ok(owner, "DELETE", "/items/" + item + "/photos/" + first, null);
        assertThat(ok(taker, "GET", "/items/" + item, null).at("/photoIds")).hasSize(4);
        refused(404, taker, "GET", "/photos/" + first, null);
    }

    @Test
    void onlyTheOwnerChangesAnItem() throws Exception {
        String item = offer(pipes());
        refused(404, taker, "PUT", "/items/" + item, pipes());
        refused(404, taker, "POST", "/items/" + item + "/status", Map.of("status", "CLOSED"));
        refused(403, owner, "POST", "/items/" + item + "/status", Map.of("status", "REMOVED"));

        ok(owner, "POST", "/items/" + item + "/status", Map.of("status", "PAUSED"));
        assertThat(find(taker, "")).isEmpty();
        refused(404, taker, "GET", "/items/" + item, null);
        refused(409, taker, "POST", "/items/" + item + "/deals", buy(1));
        ok(owner, "POST", "/items/" + item + "/status", Map.of("status", "ACTIVE"));
        assertThat(find(taker, "")).hasSize(1);
        ok(owner, "POST", "/items/" + item + "/status", Map.of("status", "CLOSED"));
        refused(409, owner, "POST", "/items/" + item + "/status", Map.of("status", "ACTIVE"));
        assertThat(ok(owner, "GET", "/items/mine?status=CLOSED", null).at("/items")).hasSize(1);
    }

    // Renting ----------------------------------------------------------------------------------

    @Test
    void rentingFromTheRequestToTheRatings() throws Exception {
        String item = offer(pipes());
        String deal = ask(taker, item, rent(10, 0, 3));

        JsonNode asked = deal(owner, deal).at("/deal");
        assertThat(asked.at("/amount").decimalValue()).isEqualByComparingTo("200"); // 5 a day, 4 days, 10 pieces
        assertThat(asked.at("/deposit").decimalValue()).isEqualByComparingTo("500");
        assertThat(asked.at("/side").asText()).isEqualTo("OWNER");
        assertThat(free(item, 0)).isEqualTo(20);
        assertThat(ok(owner, "GET", "/summary", null).at("/toAnswer").asInt()).isEqualTo(1);
        assertThat(ok(owner, "GET", "/items/mine", null).at("/items/0/requests").asInt()).isEqualTo(1);

        refused(404, taker, "POST", "/deals/" + deal + "/accept", null);
        step(owner, deal, "accept", null);
        assertThat(free(item, 3)).isEqualTo(10);
        assertThat(free(item, 4)).isEqualTo(20);
        refused(409, owner, "POST", "/deals/" + deal + "/complete", Map.of("amount", 200, "paid", true));
        step(owner, deal, "hand-over", null);
        assertThat(ok(owner, "GET", "/summary", null).at("/lentOut").asInt()).isEqualTo(1);
        assertThat(ok(taker, "GET", "/summary", null).at("/borrowed").asInt()).isEqualTo(1);
        refused(409, taker, "POST", "/deals/" + deal + "/cancel", Map.of());

        step(owner, deal, "complete", Map.of("amount", 180, "paid", false));
        assertThat(free(item, 0)).isEqualTo(20);
        step(owner, deal, "paid", null);
        refused(409, owner, "POST", "/deals/" + deal + "/paid", null);
        step(taker, deal, "rating", Map.of("stars", 4, "comment", "Good pipes"));
        refused(409, taker, "POST", "/deals/" + deal + "/rating", Map.of("stars", 1));
        step(owner, deal, "rating", Map.of("stars", 5));

        JsonNode end = deal(taker, deal);
        assertThat(end.at("/deal/finalAmount").decimalValue()).isEqualByComparingTo("180");
        assertThat(end.at("/deal/paidAt").isNull()).isFalse();
        assertThat(end.at("/rated").asBoolean()).isTrue();
        assertThat(end.at("/steps").findValuesAsText("type"))
                .containsExactly("REQUESTED", "ACCEPTED", "HANDED_OVER", "RETURNED", "PAID");
        assertThat(ok(other, "GET", "/items/" + item, null).at("/ownerRating").decimalValue()).isEqualByComparingTo("4.0");
        assertThat(notices(taker)).containsExactlyInAnyOrder("RATED", "PAID", "RETURNED", "HANDED_OVER", "ACCEPTED");
    }

    @Test
    void piecesAreNeverPromisedTwice() throws Exception {
        String item = offer(pipes());
        String first = ask(taker, item, rent(15, 2, 4));
        String second = ask(other, item, rent(10, 4, 6));
        step(owner, first, "accept", null);

        // Does not fit any more, so the other farmer is told at once
        assertThat(deal(other, second).at("/deal/status").asText()).isEqualTo("DECLINED");
        assertThat(notices(other)).containsExactly("TAKEN");
        refused(409, other, "POST", "/items/" + item + "/deals", rent(6, 3, 8));
        refused(409, other, "POST", "/items/" + item + "/deals", buy(6));
        refused(409, owner, "PUT", "/items/" + item, with(pipes(), "quantity", 14));
        refused(409, owner, "POST", "/items/" + item + "/status", Map.of("status", "CLOSED"));
        String third = ask(other, item, rent(20, 5, 8));

        step(taker, first, "cancel", Map.of("note", "Rain"));
        assertThat(free(item, 2)).isEqualTo(20);
        step(owner, third, "accept", null);
        assertThat(free(item, 5)).isZero();
    }

    @Test
    void daysMustBePossible() throws Exception {
        String item = offer(pipes());
        refused(409, taker, "POST", "/items/" + item + "/deals", rent(1, -1, 2));
        refused(409, taker, "POST", "/items/" + item + "/deals", rent(1, 3, 2));
        refused(409, taker, "POST", "/items/" + item + "/deals", rent(1, 0, 90));
        refused(409, taker, "POST", "/items/" + item + "/deals", rent(1, 110, 121));
        refused(409, taker, "POST", "/items/" + item + "/deals", Map.of("type", "RENT", "quantity", 1));
        refused(409, owner, "POST", "/items/" + item + "/deals", rent(1, 1, 2));

        String deal = ask(taker, item, rent(1, 1, 2));
        refused(409, taker, "POST", "/items/" + item + "/deals", rent(1, 5, 6));
        step(owner, deal, "accept", null);
        refused(409, owner, "POST", "/deals/" + deal + "/hand-over", null);
        refused(404, other, "GET", "/deals/" + deal, null);
    }

    // Buying -----------------------------------------------------------------------------------

    @Test
    void theLastPieceClosesTheItem() throws Exception {
        String item = offer(with(pipes(), "quantity", 2));
        String one = ask(taker, item, Map.of("type", "SALE", "quantity", 1, "price", 350));
        assertThat(deal(owner, one).at("/deal/amount").decimalValue()).isEqualByComparingTo("350");
        String two = ask(other, item, buy(2));
        step(owner, one, "accept", null);
        assertThat(deal(other, two).at("/deal/status").asText()).isEqualTo("DECLINED");
        refused(409, owner, "POST", "/deals/" + one + "/hand-over", null);
        step(owner, one, "complete", Map.of("amount", 350, "paid", true));
        assertThat(ok(other, "GET", "/items/" + item, null).at("/item/quantity").asInt()).isEqualTo(1);

        String last = ask(other, item, buy(1));
        step(owner, last, "accept", null);
        step(owner, last, "complete", Map.of("amount", 400, "paid", true));
        assertThat(find(taker, "")).isEmpty();
        assertThat(ok(owner, "GET", "/items/mine", null).at("/items/0/status").asText()).isEqualTo("CLOSED");
        // Who had a deal can still look at it
        ok(taker, "GET", "/items/" + item, null);
        assertThat(notices(other)).contains("SOLD", "TAKEN");
    }

    @Test
    void anOfferedPriceOnlyCountsWhenTheOwnerAllowsIt() throws Exception {
        String item = offer(with(pipes(), "negotiable", false));
        String deal = ask(taker, item, Map.of("type", "SALE", "quantity", 3, "price", 1));
        assertThat(deal(taker, deal).at("/deal/amount").decimalValue()).isEqualByComparingTo("1200");
        step(owner, deal, "decline", Map.of("note", "Sold at the market"));
        assertThat(deal(taker, deal).at("/reasonNote").asText()).isEqualTo("Sold at the market");
    }

    // The job ----------------------------------------------------------------------------------

    @Test
    void whatNobodyAnswersOrFinishesIsClosed() throws Exception {
        String item = offer(pipes());
        String asked = ask(taker, item, rent(1, 2, 3));
        String sale = ask(other, item, buy(1));
        step(owner, sale, "accept", null);
        job.run();
        db.flush();
        assertThat(status(asked)).isEqualTo("REQUESTED");

        sql("UPDATE exchange_deals SET answer_by = now() - interval '1 day' WHERE id = :id", asked);
        sql("UPDATE exchange_deals SET accepted_at = now() - interval '15 days' WHERE id = :id", sale);
        refused(409, owner, "POST", "/deals/" + asked + "/accept", null);
        job.run();
        db.flush();
        assertThat(status(asked)).isEqualTo("EXPIRED");
        assertThat(deal(other, sale).at("/deal/status").asText()).isEqualTo("EXPIRED");
        assertThat(notices(owner)).containsOnlyOnce("EXPIRED");
    }

    @Test
    void bothSidesAreRemindedOnceOfTheLastDayAndOnceWhenLate() throws Exception {
        String item = offer(pipes());
        String deal = ask(taker, item, rent(1, 0, 0));
        step(owner, deal, "accept", null);
        step(owner, deal, "hand-over", null);
        remind(deal);
        remind(deal);
        assertThat(notices(taker)).containsOnlyOnce("DUE");

        sql("UPDATE exchange_deals SET from_day = from_day - 3, to_day = to_day - 2 WHERE id = :id", deal);
        remind(deal);
        remind(deal);
        assertThat(notices(taker)).containsOnlyOnce("LATE");
        assertThat(notices(owner)).containsOnlyOnce("LATE");
        assertThat(free(item, 0)).isEqualTo(19);
        assertThat(deal(taker, deal).at("/steps").findValuesAsText("type")).doesNotContain("LATE", "DUE");
    }

    /** As the job does it, which waits for the morning. */
    private void remind(String deal) {
        if (dealRepository.findToRemind(TODAY).contains(UUID.fromString(deal))) dealService.remind(UUID.fromString(deal));
        db.flush();
        db.clear();
    }

    @Test
    void dealsOfClosedAccountsAreCancelled() throws Exception {
        String item = offer(pipes());
        String asked = ask(taker, item, buy(1));
        String lent = ask(other, item, rent(1, 0, 1));
        step(owner, lent, "accept", null);
        step(owner, lent, "hand-over", null);
        db.createQuery("update User set isActive = false where userId = :id").setParameter("id", owner).executeUpdate();
        db.clear();
        job.run();
        db.flush();
        assertThat(status(asked)).isEqualTo("CANCELLED");
        assertThat(deal(other, lent).at("/deal/status").asText()).isEqualTo("CANCELLED");
        assertThat(find(taker, "")).isEmpty();
    }

    // Reports ----------------------------------------------------------------------------------

    @Test
    void anAdminRemovesWhatFarmersReport() throws Exception {
        String item = offer(pipes());
        String photo = ok(owner, "POST", "/items/" + item + "/photos", Map.of("image", PICTURE)).asText();
        String deal = ask(other, item, buy(1));
        refused(409, owner, "POST", "/items/" + item + "/report", Map.of("reason", "FAKE"));
        ok(taker, "POST", "/items/" + item + "/report", Map.of("reason", "STOLEN", "note", "These are mine"));
        refused(409, taker, "POST", "/items/" + item + "/report", Map.of("reason", "FAKE"));
        refused(403, taker, "GET", "/admin/items", null);

        assertThat(ok(admin, "GET", "/summary", null).at("/reports").asInt()).isPositive();
        assertThat(ok(taker, "GET", "/summary", null).at("/reports").asInt()).isZero();
        assertThat(ok(admin, "GET", "/admin/items", null).toString()).contains(item, "These are mine", "0000000021");

        String decision = "/admin/items/" + item + "/decision";
        refused(409, admin, "POST", decision, Map.of("decision", "REMOVE"));
        ok(admin, "POST", decision, Map.of("decision", "REMOVE", "note", "Stolen"));
        assertThat(find(taker, "")).isEmpty();
        assertThat(deal(other, deal).at("/deal/status").asText()).isEqualTo("DECLINED");
        assertThat(ok(owner, "GET", "/items/" + item, null).at("/statusNote").asText()).isEqualTo("Stolen");
        assertThat(notices(owner)).contains("ITEM_REMOVED");
        refused(409, owner, "POST", "/items/" + item + "/status", Map.of("status", "ACTIVE"));
        assertThat(ok(admin, "GET", "/admin/items", null).toString()).doesNotContain(item);
        assertThat(ok(admin, "GET", "/admin/items?removed=true", null).toString()).contains(item, photo);
        assertThat(ok(admin, "GET", "/admin/photos/" + photo, null).at("/image").asText()).isEqualTo(PICTURE);
        refused(404, taker, "GET", "/photos/" + photo, null);
        refused(403, taker, "GET", "/admin/photos/" + photo, null);

        ok(admin, "POST", decision, Map.of("decision", "RESTORE"));
        assertThat(find(taker, "")).hasSize(1);
    }

    @Test
    void phonesAskForNewNotices() throws Exception {
        String until = ok(owner, "GET", "/notices/new", null).at("/until").asText();
        ask(taker, offer(pipes()), buy(2));
        JsonNode news = ok(owner, "GET", "/notices/new?since=" + until, null);
        assertThat(news.at("/count").asInt()).isEqualTo(1);
        assertThat(news.at("/newest/type").asText()).isEqualTo("REQUESTED");
        assertThat(news.at("/newest/side").asText()).isEqualTo("OWNER");
        ok(owner, "POST", "/notices/read", null);
        assertThat(ok(owner, "GET", "/notices/new?since=" + until, null).at("/count").asInt()).isZero();
    }

    private void refused(int status, UUID as, String method, String path, Object body) throws Exception {
        assertThat(send(as, method, path, body).getStatus()).as(method + " " + path).isEqualTo(status);
    }

    private JsonNode ok(UUID as, String method, String path, Object body) throws Exception {
        MockHttpServletResponse response = send(as, method, path, body);
        assertThat(response.getStatus()).as(method + " " + path + " " + response.getContentAsString()).isIn(200, 201);
        return json.readTree(response.getContentAsString()).at("/response");
    }

    private MockHttpServletResponse send(UUID as, String method, String path, Object body) throws Exception {
        db.flush();
        var request = request(HttpMethod.valueOf(method), "/api/exchange" + path)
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
