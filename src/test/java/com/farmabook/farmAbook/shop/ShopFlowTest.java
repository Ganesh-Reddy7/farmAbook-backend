package com.farmabook.farmAbook.shop;

import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;
import com.farmabook.farmAbook.common.security.JwtUtil;
import com.farmabook.farmAbook.common.util.FinancialYear;
import com.farmabook.farmAbook.cultivation.entity.ParcelCropCycle;
import com.farmabook.farmAbook.cultivation.enums.Season;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.identity.service.UserService;
import com.farmabook.farmAbook.land.entity.Parcel;
import com.farmabook.farmAbook.shop.service.ShopAdminService;
import com.farmabook.farmAbook.shop.service.ShopJob;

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
 * Agri shops from the licence to the rating, over HTTP.
 * Needs Postgres with the files in db/ up to 2027-01-21-shops.sql applied. Everything is rolled back.
 */
@SpringBootTest(properties = {"mandi.feed.api-key=", "news.feed.enabled=false", "diesel.feed.url=", "pincode.api.url="})
@AutoConfigureMockMvc
@Transactional
class ShopFlowTest {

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
    @Autowired private ShopJob job;
    @Autowired private ShopAdminService adminService;

    private UUID owner;
    private UUID farmer;
    private UUID other;
    private UUID admin;

    @BeforeEach
    void setUp() {
        owner = user("Owner", "0000000041", "BUYER");
        farmer = farmer("Farmer", "0000000042");
        other = farmer("Other", "0000000043");
        admin = user("Admin", "0000000044", "ADMIN");
        db.flush();
    }

    /** Brings goods up to 30 km for 50, and for nothing from 1000 on. */
    private static Map<String, Object> shop() {
        return new HashMap<>(Map.of("name", "Test agro shop xq", "phone", "9876543210", "pincode", GIDDALUR,
                "place", "Market road", "opensAt", "09:00", "closesAt", "19:00", "deliveryKm", 30, "deliveryCharge", 50,
                "freeFrom", 1000));
    }

    private static Map<String, Object> pesticide() {
        Map<String, Object> p = new HashMap<>(Map.of("categoryCode", "PESTICIDE", "name", "Neem spray", "brand", "Testco",
                "pack", "1 litre", "mrp", 450, "price", 400, "stock", 10, "usedFor", "Cotton, whitefly"));
        p.putAll(Map.of("registrationNo", "CIR-1", "labelColour", "BLUE", "expiresOn", TODAY.plusYears(1).toString()));
        return p;
    }

    private static Map<String, Object> tractor() {
        return new HashMap<>(Map.of("categoryCode", "TRACTOR", "name", "Test tractor 45", "pack", "1 piece", "stock", 2));
    }

    /** Sends the licence and lets the admin approve it. */
    private void licence(String type, String number) throws Exception {
        ok(owner, "PUT", "/mine/licences/" + type, Map.of("number", number, "document", PICTURE,
                "validUntil", TODAY.plusYears(1).toString()));
        decide(waiting(number), Map.of("status", "APPROVED"));
    }

    private String waiting(String number) {
        return db.createQuery("select id from ShopLicence where number = :number", UUID.class)
                .setParameter("number", number).getSingleResult().toString();
    }

    private void decide(String licence, Map<String, Object> decision) throws Exception {
        ok(admin, "POST", "/admin/licences/" + licence + "/decision", decision);
    }

    private String openShop() throws Exception {
        ok(owner, "PUT", "/mine", shop());
        licence("BUSINESS", "GST-xq");
        licence("PESTICIDE", "PL-xq");
        return ok(owner, "GET", "/mine", null).at("/shop/shop/id").asText();
    }

    private String sell(Map<String, Object> product) throws Exception {
        return ok(owner, "POST", "/products", product).asText();
    }

    private JsonNode find(String more) throws Exception {
        return ok(farmer, "GET", "/products?pincode=" + KOMAROLU + "&radius=50&text=xq" + more, null).at("/items");
    }

    private static Map<String, Object> basket(int amount, Object... productsAndQuantities) {
        var lines = new java.util.ArrayList<Map<String, Object>>();
        for (int i = 0; i < productsAndQuantities.length; i += 2) {
            lines.add(Map.of("productId", productsAndQuantities[i], "quantity", productsAndQuantities[i + 1]));
        }
        return new HashMap<>(Map.of("lines", lines, "amount", amount));
    }

    private JsonNode order(UUID as, String id) throws Exception {
        return ok(as, "GET", "/orders/" + id, null);
    }

    private void step(UUID as, String order, String step, Object body) throws Exception {
        ok(as, "POST", "/orders/" + order + "/" + step, body);
    }

    private int stock(String product) throws Exception {
        return ok(owner, "GET", "/products/" + product, null).at("/product/stock").asInt();
    }

    private void set(String entity, String id, String field, Object value) {
        db.createQuery("update " + entity + " set " + field + " = :value where id = :id").setParameter("value", value)
                .setParameter("id", UUID.fromString(id)).executeUpdate();
        db.clear();
    }

    @Test
    void productsNeedTheirLicence() throws Exception {
        refused(409, owner, "POST", "/products", pesticide());
        ok(owner, "PUT", "/mine", shop());
        assertThat(userService.getMyAccount(owner).toString()).contains("SHOP_OWNER");
        String spray = sell(pesticide());
        String tarpaulin = sell(Map.of("categoryCode", "PACKING", "name", "Tarpaulin", "pack", "1 piece", "price", 900, "stock", 5));
        assertThat(find("")).isEmpty();
        assertThat(ok(owner, "GET", "/products/mine", null).at("/items/0/licensed").asBoolean()).isFalse();
        licence("BUSINESS", "GST-xq");
        assertThat(find("")).extracting(p -> p.at("/id").asText()).containsExactly(tarpaulin);
        refused(409, farmer, "POST", "/" + shopId() + "/orders", basket(400, spray, 1));
        licence("PESTICIDE", "PL-xq");
        assertThat(find("&sort=CHEAPEST")).extracting(p -> p.at("/id").asText()).containsExactly(spray, tarpaulin);
        assertThat(find("&category=PESTICIDE")).hasSize(1);
        assertThat(ok(farmer, "GET", "/products?pincode=" + DELHI + "&text=xq", null).at("/items")).isEmpty();
        assertThat(ok(farmer, "GET", "/products?pincode=" + KOMAROLU + "&text=whitefly", null).at("/items")).isNotEmpty();
        JsonNode shops = ok(farmer, "GET", "?pincode=" + KOMAROLU + "&text=xq", null).at("/items");
        assertThat(shops.at("/0/categories")).hasSize(2);
        assertThat(ok(farmer, "GET", "?pincode=" + KOMAROLU + "&text=xq&category=SEED", null).at("/items")).isEmpty();
        assertThat(ok(farmer, "GET", "/" + shopId(), null).at("/licences")).hasSize(2);
        refused(403, farmer, "GET", "/admin/licences", null);
    }

    private String shopId() throws Exception {
        return ok(owner, "GET", "/mine", null).at("/shop/shop/id").asText();
    }

    @Test
    void aRenewedLicenceDoesNotCloseTheShopButAStoppedOneDoes() throws Exception {
        openShop();
        sell(pesticide());
        String licence = waiting("PL-xq");
        ok(owner, "PUT", "/mine/licences/PESTICIDE", Map.of("number", "PL-new", "document", PICTURE,
                "validUntil", TODAY.plusYears(2).toString()));
        assertThat(ok(admin, "GET", "/admin/licences/" + licence + "/document", null).at("/image").asText()).isEqualTo(PICTURE);
        assertThat(find("")).as("the old one still counts").hasSize(1);
        refused(409, admin, "POST", "/admin/licences/" + licence + "/decision", Map.of("status", "REJECTED"));
        decide(licence, Map.of("status", "REJECTED", "note", "Not readable"));
        assertThat(find("")).hasSize(1);
        refused(404, admin, "GET", "/admin/licences/" + licence + "/document", null);
        set("ShopLicence", licence, "activeUntil", TODAY.minusDays(1));
        assertThat(find("")).as("over").isEmpty();
        licence("PESTICIDE", "PL-new");
        assertThat(find("")).hasSize(1);
        decide(licence, Map.of("status", "STOPPED", "note", "Not valid"));
        assertThat(find("")).isEmpty();
        refused(409, owner, "PUT", "/mine/licences/PESTICIDE", Map.of("number", "PL-3", "document", PICTURE));
        assertThat(notices(owner)).contains("LICENCE_APPROVED", "LICENCE_REJECTED", "LICENCE_STOPPED");

        set("ShopLicence", waiting("GST-xq"), "validUntil", TODAY.plusDays(10));
        for (int i = 0; i < 2; i++) adminService.remindOfEnd(UUID.fromString(waiting("GST-xq")));
        db.flush();
        assertThat(notices(owner).split("LICENCE_ENDS")).hasSize(2);
    }

    @Test
    void whatIsNeededDependsOnTheCategory() throws Exception {
        openShop();
        for (String missing : List.of("mrp", "price", "registrationNo", "labelColour", "expiresOn")) {
            refused(409, owner, "POST", "/products", with(pesticide(), missing, null));
        }
        refused(409, owner, "POST", "/products", with(pesticide(), "price", 451));
        refused(409, owner, "POST", "/products", with(pesticide(), "expiresOn", TODAY.toString()));
        String id = sell(pesticide());
        set("ShopProduct", id, "expiresOn", TODAY);
        assertThat(find("")).as("expired").isEmpty();
        assertThat(ok(farmer, "GET", "/products/" + id, null).at("/orderable").asBoolean()).isFalse();
        ok(owner, "PUT", "/products/" + id, pesticide());
        ok(owner, "POST", "/products/" + id + "/stock", Map.of("stock", 0));
        assertThat(find("")).as("sold out").isEmpty();
        assertThat(find("&shop=" + shopId())).as("still in the shop").hasSize(1);
        ok(owner, "POST", "/products/" + id + "/status", Map.of("status", "PAUSED"));
        refused(404, farmer, "GET", "/products/" + id, null);
        refused(404, farmer, "PUT", "/products/" + id, pesticide());
        ok(owner, "POST", "/products/" + id + "/status", Map.of("status", "CLOSED"));
        assertThat(ok(owner, "GET", "/products/mine", null).at("/items")).isEmpty();
    }

    @Test
    void anOrderIsBroughtPaidAndRated() throws Exception {
        String shop = openShop();
        String spray = sell(pesticide());
        String crate = sell(Map.of("categoryCode", "PACKING", "name", "Crate", "pack", "1 piece", "price", 100, "stock", 5));
        String orders = "/" + shop + "/orders";
        Map<String, Object> home = Map.of("pincode", KOMAROLU, "place", "Near the school");
        refused(409, farmer, "POST", orders, basket(399, spray, 1));
        refused(409, farmer, "POST", orders, basket(600, crate, 6));
        refused(409, farmer, "POST", orders, basket(200, crate, 1, crate, 1));
        refused(409, farmer, "POST", orders, with(basket(450, spray, 1), "delivery", Map.of("pincode", DELHI, "place", "Far")));
        refused(409, farmer, "POST", orders, with(basket(400, spray, 1), "delivery", home));
        assertThat(stock(spray)).as("nothing was taken").isEqualTo(10);
        String id = ok(farmer, "POST", orders, with(basket(950, spray, 2, crate, 1), "delivery", home)).asText();
        assertThat(stock(spray)).isEqualTo(8);
        JsonNode o = order(owner, id);
        assertThat(o.at("/order/amount").asInt()).isEqualTo(950);
        assertThat(o.at("/deliveryCharge").asInt()).isEqualTo(50);
        assertThat(o.at("/order/phone").asText()).isEqualTo("0000000042");
        assertThat(o.at("/place").asText()).isEqualTo("Near the school");
        refused(404, other, "GET", "/orders/" + id, null);
        refused(404, farmer, "POST", "/orders/" + id + "/accept", null);
        assertThat(ok(owner, "GET", "/summary", null).at("/ordersToDo").asInt()).isEqualTo(1);
        step(owner, id, "accept", null);
        step(owner, id, "ready", null);
        refused(409, farmer, "POST", "/orders/" + id + "/cancel", Map.of());
        Map<String, Object> cost = Map.of("cycleId", sownCrop(farmer), "shopOrderId", id, "date", TODAY.toString());
        refused(409, farmer, "POST", "/api/investments?amount=950", cost);
        step(owner, id, "complete", Map.of("paid", false));
        step(owner, id, "paid", null);
        refused(409, owner, "POST", "/orders/" + id + "/paid", null);
        step(farmer, id, "rating", Map.of("stars", 5));
        assertThat(find("&sort=BEST_RATED").at("/0/rating").asInt()).isEqualTo(5);
        assertThat(order(farmer, id).at("/steps").findValuesAsText("type"))
                .containsExactly("PLACED", "ACCEPTED", "READY", "COMPLETED", "PAID");
        ok(farmer, "POST", "/api/investments?amount=950", cost);
        refused(409, farmer, "POST", "/api/investments?amount=950", cost);
        assertThat(ok(farmer, "GET", "/api/investments/of-shop-order/" + id, null)).hasSize(1);

        String big = ok(farmer, "POST", orders, with(basket(1200, spray, 3), "delivery", home)).asText();
        assertThat(order(farmer, big).at("/deliveryCharge").asInt()).as("free from 1000").isZero();
    }

    @Test
    void goodsComeBackWhenAnOrderEndsEarly() throws Exception {
        String shop = openShop();
        String spray = sell(with(pesticide(), "pickupOnly", true));
        String orders = "/" + shop + "/orders";
        refused(409, farmer, "POST", orders, with(basket(450, spray, 1), "delivery",
                Map.of("pincode", KOMAROLU, "place", "Home")));
        assertThat(find("&delivered=true")).isEmpty();
        String declined = ok(farmer, "POST", orders, basket(800, spray, 2)).asText();
        step(owner, declined, "decline", Map.of("note", "Closed"));
        assertThat(stock(spray)).isEqualTo(10);
        String cancelled = ok(farmer, "POST", orders, basket(800, spray, 2)).asText();
        step(farmer, cancelled, "cancel", Map.of());
        refused(409, farmer, "POST", "/orders/" + cancelled + "/cancel", Map.of());
        String old = ok(farmer, "POST", orders, basket(800, spray, 2)).asText();
        assertThat(order(farmer, old).at("/place").asText()).as("the shop").isEqualTo("Market road");
        job.run();
        db.flush();
        db.clear();
        assertThat(order(farmer, old).at("/order/status").asText()).isEqualTo("PLACED");
        set("ShopOrder", old, "answerBy", TODAY.minusDays(1).atStartOfDay());
        job.run();
        db.flush();
        db.clear();
        assertThat(order(farmer, old).at("/order/status").asText()).isEqualTo("EXPIRED");
        assertThat(stock(spray)).isEqualTo(10);
    }

    @Test
    void farmersAskForThePriceOfATractor() throws Exception {
        String shop = openShop();
        String tractor = sell(tractor());
        refused(409, farmer, "POST", "/" + shop + "/orders", basket(1, tractor, 1));
        String spray = sell(pesticide());
        refused(409, farmer, "POST", "/products/" + spray + "/enquiries", Map.of("quantity", 1));
        String ask = "/products/" + tractor + "/enquiries";
        String id = ok(farmer, "POST", ask, Map.of("quantity", 1, "needsLoan", true, "message", "With hitch?")).asText();
        refused(409, farmer, "POST", ask, Map.of("quantity", 1));
        assertThat(ok(owner, "GET", "/enquiries?side=SHOP&status=OPEN", null).at("/items/0/needsLoan").asBoolean()).isTrue();
        assertThat(ok(owner, "GET", "/summary", null).at("/enquiriesToAnswer").asInt()).isEqualTo(1);
        refused(404, other, "GET", "/enquiries/" + id, null);
        refused(409, farmer, "POST", "/enquiries/" + id + "/order", Map.of());
        Map<String, Object> answer = Map.of("price", 700000, "validUntil", TODAY.plusDays(7).toString(), "answer", "Yes");
        refused(404, farmer, "POST", "/enquiries/" + id + "/answer", answer);
        refused(409, owner, "POST", "/enquiries/" + id + "/answer", with(answer, "validUntil", TODAY.minusDays(1).toString()));
        ok(owner, "POST", "/enquiries/" + id + "/answer", answer);
        ok(owner, "POST", "/enquiries/" + id + "/answer", with(answer, "price", 690000));
        String order = ok(farmer, "POST", "/enquiries/" + id + "/order", Map.of()).asText();
        assertThat(order(farmer, order).at("/order/amount").asInt()).isEqualTo(690000);
        assertThat(order(farmer, order).at("/enquiryId").asText()).isEqualTo(id);
        assertThat(stock(tractor)).isEqualTo(1);
        assertThat(ok(farmer, "GET", "/enquiries/" + id, null).at("/status").asText()).isEqualTo("ORDERED");

        String late = ok(other, "POST", ask, Map.of("quantity", 1)).asText();
        ok(owner, "POST", "/enquiries/" + late + "/answer", answer);
        set("ShopEnquiry", late, "validUntil", TODAY.minusDays(1));
        refused(409, other, "POST", "/enquiries/" + late + "/order", Map.of());
        job.run();
        db.flush();
        db.clear();
        assertThat(ok(other, "GET", "/enquiries/" + late, null).at("/status").asText()).isEqualTo("EXPIRED");
        String closed = ok(other, "POST", ask, Map.of("quantity", 1)).asText();
        ok(other, "POST", "/enquiries/" + closed + "/close", null);
        assertThat(notices(owner)).contains("ENQUIRED", "ENQUIRY_CLOSED");
    }

    @Test
    void adminsRemoveWhatFarmersReport() throws Exception {
        openShop();
        String id = sell(pesticide());
        String photo = ok(owner, "POST", "/products/" + id + "/photos", Map.of("image", PICTURE)).asText();
        assertThat(find("").at("/0/photoId").asText()).isEqualTo(photo);
        refused(409, owner, "POST", "/products/" + id + "/reports", Map.of("reason", "FAKE"));
        ok(farmer, "POST", "/products/" + id + "/reports", Map.of("reason", "FAKE", "note", "No label"));
        refused(409, farmer, "POST", "/products/" + id + "/reports", Map.of("reason", "FAKE"));
        assertThat(ok(admin, "GET", "/admin/products", null).toString()).contains(id, "No label");
        String decision = "/admin/products/" + id + "/decision";
        refused(409, admin, "POST", decision, Map.of("decision", "REMOVE"));
        refused(409, admin, "POST", decision, Map.of("decision", "RESTORE"));
        ok(admin, "POST", decision, Map.of("decision", "REMOVE", "note", "Not registered"));
        assertThat(find("")).isEmpty();
        assertThat(ok(owner, "GET", "/products/" + id, null).at("/statusNote").asText()).isEqualTo("Not registered");
        refused(409, owner, "POST", "/products/" + id + "/status", Map.of("status", "ACTIVE"));
        refused(409, owner, "POST", "/products/" + id + "/status", Map.of("status", "CLOSED"));
        refused(404, farmer, "GET", "/products/photos/" + photo, null);
        ok(admin, "GET", "/products/photos/" + photo, null);
        assertThat(ok(admin, "GET", "/admin/products?removed=true", null).toString()).contains(id);
        ok(admin, "POST", decision, Map.of("decision", "RESTORE"));
        assertThat(find("")).hasSize(1);
    }

    @Test
    void aClosedShopTakesNoOrders() throws Exception {
        String shop = openShop();
        String spray = sell(pesticide());
        ok(owner, "POST", "/mine/open", Map.of("open", false));
        assertThat(find("")).isEmpty();
        refused(409, farmer, "POST", "/" + shop + "/orders", basket(400, spray, 1));
        ok(owner, "POST", "/mine/open", Map.of("open", true));
        String until = ok(owner, "GET", "/notices/new", null).at("/until").asText();
        ok(farmer, "POST", "/" + shop + "/orders", basket(400, spray, 1));
        JsonNode news = ok(owner, "GET", "/notices/new?since=" + until, null);
        assertThat(news.at("/newest/type").asText()).isEqualTo("PLACED");
        assertThat(news.at("/newest/title").asText()).isEqualTo("Neem spray");
        ok(owner, "POST", "/notices/read", null);
        assertThat(ok(owner, "GET", "/notices/new?since=" + until, null).at("/count").asInt()).isZero();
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
        u.setEmail(name.toLowerCase() + "@shop.test");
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
        var request = request(HttpMethod.valueOf(method), path.startsWith("/api") ? path : "/api/shops" + path)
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
