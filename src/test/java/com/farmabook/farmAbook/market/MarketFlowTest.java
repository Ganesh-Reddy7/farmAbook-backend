package com.farmabook.farmAbook.market;

import com.farmabook.farmAbook.catalog.crop.entity.CropCategory;
import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;
import com.farmabook.farmAbook.catalog.crop.entity.CropMsp;
import com.farmabook.farmAbook.catalog.location.entity.Village;
import com.farmabook.farmAbook.common.security.JwtUtil;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.market.service.MarketExpiryJob;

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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * The whole way of an order over HTTP: two farmers, one buyer and an admin.
 * Needs Postgres with db/2026-12-25-e-market.sql applied. Everything is rolled back.
 */
@SpringBootTest(properties = {"market.payment.upi-id=market@test", "mandi.feed.api-key=", "news.feed.enabled=false"})
@AutoConfigureMockMvc
@Transactional
class MarketFlowTest {

    private static final String PICTURE = Base64.getEncoder().encodeToString(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0, 1});

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper json;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private EntityManager db;
    @Autowired private MarketExpiryJob expiryJob;

    private UUID anil;
    private UUID bala;
    private UUID buyer;
    private UUID admin;
    private UUID inspector;
    private CropMetaData rice;
    private Village village;
    private UUID state;

    @BeforeEach
    void setUp() throws Exception {
        // An own crop, so that data already in the database cannot change the results
        rice = new CropMetaData();
        rice.setCropCode("MARKET-TEST");
        rice.setCropName("Test rice");
        rice.setCategory(db.createQuery("select c from CropCategory c", CropCategory.class).setMaxResults(1).getSingleResult());
        rice.setVernacularNames(Map.of());
        db.persist(rice);
        CropMsp msp = new CropMsp();
        msp.setCrop(rice);
        msp.setSeason("Kharif");
        msp.setPrice(BigDecimal.valueOf(1900));
        msp.setEffectiveFrom(LocalDate.now().minusDays(1));
        db.persist(msp);
        village = db.createQuery("select v from Village v", Village.class).setMaxResults(1).getSingleResult();
        state = village.getSubDistrict().getDistrict().getState().getId();
        anil = addUser("Anil", 1, true);
        bala = addUser("Bala", 2, true);
        buyer = addUser("Buyer", 3, false);
        admin = addUser("Admin", 4, false);
        addRole(admin, "ADMIN");
        ok(buyer, "PUT", "/profile", Map.of("displayName", "Sri Mills", "buyerType", "MILLER", "address", "1 Mill Road, Mallapur - 504001",
                "districtId", village.getSubDistrict().getDistrict().getId(), "upiId", "mill@bank"));
        ok(buyer, "POST", "/profile/verification", Map.of("documentType", "GST", "image", PICTURE));
        ok(admin, "POST", "/admin/verifications/" + buyer + "/approve", null);
    }

    @Test
    void bulkOrderFromTwoFarmersIsPaidDeliveredAndRated() throws Exception {
        String cheap = addListing(anil, 30, 2000);
        String dear = addListing(bala, 50, 2200);

        JsonNode quote = ok(buyer, "POST", "/orders/quote", quoteFor(60));
        assertThat(quote.at("/missingQuantity").decimalValue()).isEqualByComparingTo("0");
        assertThat(quote.at("/total").decimalValue()).isEqualByComparingTo("126000"); // 30 x 2000 + 30 x 2200

        String order = place(line(cheap, 30, 2000), line(dear, 30, 2200));
        assertThat(left(cheap)).isEqualByComparingTo("0");
        assertThat(left(dear)).isEqualByComparingTo("20");

        // A farmer sees the own part only, and no contacts yet
        JsonNode forAnil = ok(anil, "GET", "/orders/" + order, null);
        assertThat(forAnil.at("/items")).hasSize(1);
        assertThat(forAnil.at("/order/amount").decimalValue()).isEqualByComparingTo("60000");
        assertThat(forAnil.at("/buyerPhone").isNull()).isTrue();
        assertThat(forAnil.at("/deliveryAddress").isNull()).isTrue();

        assertThat(ok(anil, "GET", "/summary", null).at("/ordersToDo").asInt()).isEqualTo(1);
        answer(anil, order, "accept");
        assertThat(ok(anil, "GET", "/summary", null).at("/ordersToDo").asInt()).isZero();
        assertThat(statusOf(order)).isEqualTo("AWAITING_FARMERS");
        answer(bala, order, "accept");
        assertThat(ok(buyer, "GET", "/orders/" + order, null).at("/payTo/upiId").asText()).isEqualTo("market@test");

        pay(order, "TXN123456");
        ok(buyer, "POST", "/orders/" + order + "/schedule-pickup", pickup());
        assertThat(ok(anil, "GET", "/orders/" + order, null).at("/buyerPhone").asText()).isNotEmpty();
        answer(anil, order, "hand-over");
        assertThat(call(buyer, "POST", "/orders/" + order + "/delivered", null)).isEqualTo(409);
        answer(bala, order, "hand-over");
        ok(buyer, "POST", "/orders/" + order + "/delivered", null);
        assertThat(statusOf(order)).isEqualTo("COMPLETED");
        assertThat(call(buyer, "POST", "/orders/" + order + "/delivered", null)).isEqualTo(409);

        assertThat(ok(anil, "GET", "/summary", null).at("/moneyComing").decimalValue()).isEqualByComparingTo("60000");
        JsonNode payouts = ok(admin, "GET", "/admin/orders/" + order, null).at("/payouts");
        assertThat(payouts).hasSize(2);
        String payout = payouts.get(0).at("/id").asText();
        ok(admin, "POST", "/admin/payouts/" + payout + "/paid", Map.of("reference", "BANK12345"));
        assertThat(call(admin, "POST", "/admin/payouts/" + payout + "/paid", Map.of("reference", "BANK12346"))).isEqualTo(409);

        String item = itemOf(anil, order);
        ok(buyer, "POST", "/orders/" + order + "/items/" + item + "/rating", Map.of("stars", 4, "comment", "Clean"));
        assertThat(call(buyer, "POST", "/orders/" + order + "/items/" + item + "/rating", Map.of("stars", 1))).isEqualTo(409);
        assertThat(ok(anil, "GET", "/profile", null).at("/rating").decimalValue()).isEqualByComparingTo("4");

        assertThat(ok(anil, "GET", "/notifications/unread-count", null).asInt()).isGreaterThan(3);
        ok(anil, "POST", "/notifications/read", null);
        assertThat(ok(anil, "GET", "/notifications/unread-count", null).asInt()).isZero();
        assertThat(ok(admin, "GET", "/admin/overview", null).at("/topCrops")).isNotEmpty();
        assertThat(ok(admin, "GET", "/admin/overview", null).at("/months")).isNotEmpty();
    }

    @Test
    void declinedPartGoesBackOnSaleAndIsNotPaid() throws Exception {
        String a = addListing(anil, 30, 2000);
        String b = addListing(bala, 30, 2100);
        String order = place(line(a, 10, 2000), line(b, 10, 2100));
        answer(anil, order, "decline");
        answer(bala, order, "accept");
        assertThat(left(a)).isEqualByComparingTo("30");
        JsonNode detail = ok(buyer, "GET", "/orders/" + order, null);
        assertThat(detail.at("/payTo/amount").decimalValue()).isEqualByComparingTo("21000");

        ok(buyer, "POST", "/orders/" + order + "/cancel", null);
        assertThat(left(b)).isEqualByComparingTo("30");
        assertThat(call(buyer, "POST", "/orders/" + order + "/payment", Map.of("reference", "TXN000001"))).isEqualTo(409);
    }

    @Test
    void orderIsRefusedWhenItDoesNotFitTheListing() throws Exception {
        String a = addListing(anil, 30, 2000);
        assertThat(call(buyer, "POST", "/orders", order(line(a, 31, 2000)))).as("too much").isEqualTo(409);
        assertThat(call(buyer, "POST", "/orders", order(line(a, 1, 2000)))).as("too little").isEqualTo(409);
        assertThat(call(buyer, "POST", "/orders", order(line(a, 10, 1500)))).as("other price").isEqualTo(409);
        assertThat(call(bala, "POST", "/orders", order(line(a, 10, 2000)))).as("not verified").isEqualTo(409);
        assertThat(call(buyer, "POST", "/orders", Map.of("lines", "x"))).as("unreadable").isEqualTo(400);
        assertThat(call(buyer, "GET", "/orders?side=NONE", null)).as("unknown side").isEqualTo(400);
        assertThat(left(a)).isEqualByComparingTo("30");
    }

    @Test
    void counterOfferBecomesAnOrderWithTheNewPrice() throws Exception {
        String a = addListing(anil, 30, 2000);
        String offer = ok(buyer, "POST", "/listings/" + a + "/offers", Map.of("quantity", 20, "price", 1800)).at("/id").asText();
        assertThat(call(buyer, "POST", "/offers/" + offer + "/accept", null)).as("own offer").isEqualTo(409);
        ok(anil, "POST", "/offers/" + offer + "/counter", Map.of("price", 1900));
        assertThat(call(anil, "POST", "/offers/" + offer + "/accept", null)).as("own counter offer").isEqualTo(409);
        String order = ok(buyer, "POST", "/offers/" + offer + "/accept", null).asText();
        JsonNode detail = ok(buyer, "GET", "/orders/" + order, null);
        assertThat(detail.at("/order/status").asText()).isEqualTo("AWAITING_PAYMENT");
        assertThat(detail.at("/order/amount").decimalValue()).isEqualByComparingTo("38000");
        assertThat(left(a)).isEqualByComparingTo("10");
        assertThat(ok(anil, "GET", "/offers?side=SELLING", null).at("/items/0/status").asText()).isEqualTo("ACCEPTED");
        assertThat(ok(anil, "GET", "/offers?side=SELLING&status=ACCEPTED,EXPIRED", null).at("/items")).hasSize(1);
        assertThat(ok(buyer, "GET", "/offers?side=BUYING&status=PENDING", null).at("/items")).isEmpty();
        assertThat(ok(anil, "GET", "/orders?side=SELLING&status=AWAITING_PAYMENT", null).at("/items")).hasSize(1);
        assertThat(ok(anil, "GET", "/orders?side=SELLING&status=COMPLETED", null).at("/items")).isEmpty();
        assertThat(ok(buyer, "GET", "/orders?side=BUYING&status=AWAITING_PAYMENT,PAID", null).at("/items")).hasSize(1);
        assertThat(ok(bala, "GET", "/orders?side=SELLING&status=AWAITING_PAYMENT", null).at("/items")).as("of others").isEmpty();
        assertThat(ok(anil, "GET", "/listings/mine?status=ACTIVE", null).at("/items")).hasSize(1);
        assertThat(ok(anil, "GET", "/listings/mine?status=PAUSED,CLOSED", null).at("/items")).isEmpty();
        assertThat(call(anil, "GET", "/orders?side=SELLING&status=NONE", null)).as("unknown status").isEqualTo(400);
    }

    @Test
    void partialRefundIsSharedBetweenFarmersToTheLastPaisa() throws Exception {
        String a = addListing(anil, 30, 1000);
        String b = addListing(bala, 30, 2000);
        String order = place(line(a, 10, 1000), line(b, 10, 2000));
        answer(anil, order, "accept");
        answer(bala, order, "accept");
        pay(order, "TXN777777");
        ok(buyer, "POST", "/orders/" + order + "/schedule-pickup", pickup());
        answer(anil, order, "hand-over");
        answer(bala, order, "hand-over");
        ok(buyer, "POST", "/orders/" + order + "/dispute", Map.of("reason", "QUALITY", "description", "Wet", "image", PICTURE));
        assertThat(call(admin, "POST", "/admin/disputes/" + order + "/resolve",
                Map.of("refundAmount", 30001, "resolution", "x"))).isEqualTo(409);
        ok(admin, "POST", "/admin/disputes/" + order + "/resolve", Map.of("refundAmount", 100, "resolution", "Small part wet"));

        BigDecimal sum = BigDecimal.ZERO;
        for (JsonNode payout : ok(admin, "GET", "/admin/orders/" + order, null).at("/payouts")) {
            sum = sum.add(payout.at("/amount").decimalValue());
        }
        assertThat(sum).isEqualByComparingTo("30000");
        assertThat(statusOf(order)).isEqualTo("COMPLETED");
    }

    @Test
    void refundBeforeThePickupPutsTheCropBackOnSale() throws Exception {
        String a = addListing(anil, 30, 1000);
        String order = place(line(a, 10, 1000));
        answer(anil, order, "accept");
        pay(order, "TXN888888");
        ok(anil, "POST", "/orders/" + order + "/dispute", Map.of("reason", "OTHER", "description", "Rain spoiled it"));
        assertThat(call(admin, "POST", "/admin/disputes/" + order + "/resolve",
                Map.of("refundAmount", 0, "resolution", "x"))).as("nothing was handed over").isEqualTo(409);
        ok(admin, "POST", "/admin/disputes/" + order + "/resolve", Map.of("refundAmount", 10000, "resolution", "Not picked up"));
        assertThat(statusOf(order)).isEqualTo("REFUNDED");
        assertThat(left(a)).isEqualByComparingTo("30");
    }

    @Test
    void aFarmerBringsTheCropWithABookedVehicle() throws Exception {
        String order = place(line(addListing(anil, 30, 2000), 10, 2000), line(addListing(bala, 30, 2100), 10, 2100));
        UUID driver = addUser("Driver", 6, false);
        String offering = addVehicle(driver);
        Map<String, Object> booking = transport(offering, 1);
        answer(anil, order, "accept");
        answer(bala, order, "accept");
        assertThat(call(anil, "POST", "/orders/" + order + "/transport", booking)).as("not paid yet").isEqualTo(409);
        pay(order, "TXN888888");
        assertThat(call(buyer, "POST", "/orders/" + order + "/transport", booking)).isEqualTo(403);
        assertThat(ok(buyer, "GET", "/summary", null).at("/ordersToDo").asInt()).isEqualTo(1);

        // A request does not count yet, and the buyer hears nothing of it
        String first = ok(anil, "POST", "/orders/" + order + "/transport", booking).asText();
        assertThat(call(anil, "POST", "/orders/" + order + "/transport", transport(offering, 2))).as("twice").isEqualTo(409);
        assertThat(ok(anil, "GET", "/orders/" + order, null).at("/items/0/transport/bookingId").asText()).isEqualTo(first);
        assertThat(ofAnil(order).at("/transport").isNull()).isTrue();
        assertThat(call(anil, "POST", "/orders/" + order + "/items/" + itemOf(anil, order) + "/hand-over", null)).isEqualTo(409);
        ok(anil, "POST", "/services/bookings/" + first + "/cancel", Map.of("reason", "OTHER"));
        assertThat(notices(buyer)).doesNotContain("TRANSPORT_CANCELLED", "TRANSPORT_BOOKED");

        String second = ok(anil, "POST", "/orders/" + order + "/transport", transport(offering, 2)).asText();
        ok(driver, "POST", "/services/bookings/" + second + "/accept", null);
        assertThat(notices(buyer)).containsOnlyOnce("TRANSPORT_BOOKED");
        assertThat(ofAnil(order).at("/transport/day").asText()).isEqualTo(LocalDate.now().plusDays(2).toString());
        assertThat(ofAnil(order).at("/transport/bookingId").isNull()).as("only for the farmer").isTrue();
        ok(driver, "POST", "/services/bookings/" + second + "/cancel", Map.of("reason", "OTHER"));
        assertThat(notices(buyer)).containsOnlyOnce("TRANSPORT_CANCELLED");

        String third = ok(anil, "POST", "/orders/" + order + "/transport", transport(offering, 3)).asText();
        ok(driver, "POST", "/services/bookings/" + third + "/accept", null);
        assertThat(ok(anil, "GET", "/orders/of-booking/" + third, null).at("/id").asText()).isEqualTo(order);
        assertThat(ok(driver, "GET", "/orders/of-booking/" + third, null).isNull()).isTrue();
        assertThat(ok(anil, "GET", "/summary", null).at("/ordersToDo").asInt()).isEqualTo(1);

        // Anil does not wait for the pickup of the other farmer's part, which can still be planned
        answer(anil, order, "hand-over");
        assertThat(statusOf(order)).isEqualTo("PAID");
        assertThat(call(bala, "POST", "/orders/" + order + "/items/" + itemOf(bala, order) + "/hand-over", null)).isEqualTo(409);
        ok(buyer, "POST", "/orders/" + order + "/schedule-pickup", pickup());
        assertThat(notices(bala)).contains("PICKUP_SCHEDULED");
        assertThat(notices(anil)).doesNotContain("PICKUP_SCHEDULED");
        answer(bala, order, "hand-over");
        assertThat(statusOf(order)).isEqualTo("IN_TRANSIT");
        ok(buyer, "POST", "/orders/" + order + "/delivered", null);
        assertThat(statusOf(order)).isEqualTo("COMPLETED");
    }

    @Test
    void theBuyerHasNothingToCollectWhenAllBringTheirCrop() throws Exception {
        String order = place(line(addListing(anil, 30, 2000), 10, 2000));
        UUID driver = addUser("Driver", 6, false);
        String offering = addVehicle(driver);
        answer(anil, order, "accept");
        pay(order, "TXN999999");
        String booking = ok(anil, "POST", "/orders/" + order + "/transport", transport(offering, 2)).asText();
        ok(driver, "POST", "/services/bookings/" + booking + "/accept", null);
        assertThat(ok(buyer, "GET", "/summary", null).at("/ordersToDo").asInt()).isZero();
        assertThat(call(buyer, "POST", "/orders/" + order + "/schedule-pickup", pickup())).isEqualTo(409);
        answer(anil, order, "hand-over");
        assertThat(statusOf(order)).isEqualTo("IN_TRANSIT");
        ok(buyer, "POST", "/orders/" + order + "/delivered", null);
        assertThat(ok(anil, "GET", "/summary", null).at("/moneyComing").decimalValue()).isEqualByComparingTo("20000");
    }

    @Test
    void unansweredOrderExpiresAndTheListingIsPaused() throws Exception {
        String a = addListing(anil, 30, 1000);
        String order = place(line(a, 10, 1000));
        db.createNativeQuery("update market_orders set due_at = now() - interval '1 day' where id = :id")
                .setParameter("id", UUID.fromString(order)).executeUpdate();
        db.clear();
        expiryJob.expireOrders();
        db.flush();
        assertThat(statusOf(order)).isEqualTo("CANCELLED");
        assertThat(ok(anil, "GET", "/listings/" + a, null).at("/listing/status").asText()).isEqualTo("PAUSED");
        assertThat(left(a)).isEqualByComparingTo("30");
    }

    @Test
    void othersCannotTouchWhatIsNotTheirs() throws Exception {
        String a = addListing(anil, 30, 1000);
        String order = place(line(a, 10, 1000));
        String item = itemOf(anil, order);
        assertThat(call(bala, "GET", "/orders/" + order, null)).isEqualTo(403);
        assertThat(call(bala, "POST", "/orders/" + order + "/items/" + item + "/accept", null)).isEqualTo(403);
        assertThat(call(bala, "POST", "/orders/" + order + "/cancel", null)).isEqualTo(403);
        assertThat(call(bala, "PATCH", "/listings/" + a + "/status", Map.of("status", "CLOSED"))).isEqualTo(403);
        assertThat(call(bala, "GET", "/admin/overview", null)).isEqualTo(403);
        assertThat(call(null, "GET", "/listings", null)).isIn(401, 403);
        assertThat(call(buyer, "POST", "/listings", listing(5, 1000))).as("buyers have no farm").isIn(403, 404);
    }

    @Test
    void searchAvailabilityPriceFilesAndInspection() throws Exception {
        String a = addListing(anil, 30, 2000);
        addListing(bala, 20, 2600);
        JsonNode found = ok(buyer, "GET", "/listings?cropId=" + rice.getId() + "&stateId=" + state + "&minGrade=B&sort=PRICE_HIGH", null);
        assertThat(found.at("/items")).hasSize(2);
        assertThat(found.at("/items/0/price").decimalValue()).isEqualByComparingTo("2600");
        for (String sort : List.of("NEWEST", "PRICE_LOW", "RATING")) {
            ok(buyer, "GET", "/listings?sort=" + sort, null);
        }
        JsonNode available = null;
        for (JsonNode crop : ok(buyer, "GET", "/availability?stateId=" + state, null)) {
            if (crop.at("/cropId").asText().equals(rice.getId().toString())) available = crop;
        }
        assertThat(available).isNotNull();
        assertThat(available.at("/quantity").decimalValue()).isEqualByComparingTo("50");
        assertThat(available.at("/averagePrice").decimalValue()).isEqualByComparingTo("2240");
        // Two listings are too few to learn from, so the support price is used
        JsonNode price = ok(anil, "GET", "/price-suggestion?cropId=" + rice.getId() + "&stateId=" + state, null);
        assertThat(price.at("/basis").asText()).isEqualTo("MSP");

        String file = ok(anil, "POST", "/listings/" + a + "/files", Map.of("kind", "PHOTO", "image", PICTURE)).at("/id").asText();
        assertThat(ok(buyer, "GET", "/files/" + file, null).at("/image").asText()).isEqualTo(PICTURE);
        assertThat(call(anil, "POST", "/listings/" + a + "/files", Map.of("kind", "INSPECTION_REPORT", "image", PICTURE))).isEqualTo(403);
        assertThat(call(anil, "POST", "/listings/" + a + "/files", Map.of("kind", "PHOTO", "image", "aGVsbG8="))).isEqualTo(409);
        ok(anil, "POST", "/listings/" + a + "/inspection", null);
        assertThat(call(buyer, "GET", "/admin/inspections", null)).isEqualTo(403);
        assertThat(ok(admin, "GET", "/admin/inspections", null)).isNotEmpty();
        inspector = addUser("Inspector", 5, false);
        addRole(inspector, "QUALITY_INSPECTOR");
        JsonNode request = null;
        for (JsonNode row : ok(inspector, "GET", "/admin/inspections", null)) {
            if (row.at("/listing/id").asText().equals(a.toString())) request = row;
        }
        assertThat(request).isNotNull();
        assertThat(request.at("/farmerPhone").asText()).isNotBlank();
        assertThat(request.at("/villageName").asText()).isNotBlank();
        for (String path : List.of("overview", "verifications", "payments", "payouts", "disputes")) {
            assertThat(call(inspector, "GET", "/admin/" + path, null)).as(path).isEqualTo(403);
        }
        ok(inspector, "POST", "/admin/inspections/" + a, Map.of("passed", true, "note", "Dry and clean", "image", PICTURE));
        assertThat(ok(buyer, "GET", "/listings?inspected=true&cropId=" + rice.getId(), null).at("/items")).hasSize(1);
        // Another grade than the one inspected
        Map<String, Object> changed = new HashMap<>(listing(30, 2000));
        changed.put("grade", "B");
        ok(anil, "PUT", "/listings/" + a, changed);
        assertThat(ok(buyer, "GET", "/listings?inspected=true&cropId=" + rice.getId(), null).at("/items")).isEmpty();
        // The inspection and its photo stay, but no longer belong to the listing
        JsonNode mine = ok(inspector, "GET", "/admin/inspections/done", null).at("/items");
        assertThat(mine).hasSize(1);
        assertThat(mine.at("/0/passed").asBoolean()).isTrue();
        assertThat(mine.at("/0/grade").asText()).as("as inspected").isEqualTo("A");
        assertThat(mine.at("/0/inspectorName").asText()).isEqualTo("Inspector");
        String photo = mine.at("/0/fileId").asText();
        assertThat(ok(inspector, "GET", "/files/" + photo, null).at("/image").asText()).isEqualTo(PICTURE);
        assertThat(ok(buyer, "GET", "/listings/" + a, null).at("/files").toString()).doesNotContain(photo);
        assertThat(call(anil, "DELETE", "/listings/" + a + "/files/" + photo, null)).isEqualTo(404);
        assertThat(ok(inspector, "GET", "/admin/inspections/done?passed=false", null).at("/items")).isEmpty();
        assertThat(ok(admin, "GET", "/admin/inspections/done", null).at("/items").toString()).contains(photo);
        assertThat(call(buyer, "GET", "/admin/inspections/done", null)).isEqualTo(403);
        UUID first = inspector;
        inspector = addUser("Second", 6, false);
        addRole(inspector, "QUALITY_INSPECTOR");
        assertThat(ok(inspector, "GET", "/admin/inspections/done", null).at("/items")).as("of others").isEmpty();
        inspector = first;

        assertThat(call(buyer, "POST", "/orders", Map.of("lines", List.of(line(a, 5, 2500)),
                "deliveryAddress", "Mill Road"))).as("no pincode").isEqualTo(409);
        ok(buyer, "POST", "/listings/" + a + "/samples", null);
        JsonNode sample = ok(anil, "GET", "/samples?side=SELLING", null).at("/items/0");
        assertThat(sample.at("/address").asText()).isEqualTo("1 Mill Road, Mallapur - 504001");
        assertThat(sample.at("/buyerPhone").asText()).isNotBlank();
        assertThat(sample.at("/buyerType").asText()).isNotBlank();
        assertThat(sample.at("/buyerState").asText()).isNotBlank();
        ok(anil, "POST", "/samples/" + sample.at("/id").asText() + "/sent", null);
        JsonNode sent = ok(anil, "GET", "/samples?side=SELLING", null).at("/items/0");
        assertThat(sent.at("/buyerPhone")).as("still needed to ask whether it arrived").isEqualTo(sample.at("/buyerPhone"));
        JsonNode bought = ok(buyer, "GET", "/samples?side=BUYING", null).at("/items/0");
        assertThat(bought.at("/status").asText()).isEqualTo("SENT");
        assertThat(bought.at("/buyerPhone").isNull()).isTrue();

        ok(buyer, "POST", "/listings/" + a + "/samples", null);
        String second = ok(anil, "GET", "/samples?side=SELLING", null).at("/items/0/id").asText();
        ok(anil, "POST", "/samples/" + second + "/decline", null);
        JsonNode declined = ok(anil, "GET", "/samples?side=SELLING", null).at("/items/0");
        assertThat(declined.at("/status").asText()).isEqualTo("DECLINED");
        assertThat(ok(anil, "GET", "/samples?side=SELLING&status=SENT", null).at("/items")).hasSize(1);
        assertThat(ok(buyer, "GET", "/samples?side=BUYING&status=REQUESTED", null).at("/items")).isEmpty();
        assertThat(declined.at("/buyerPhone").isNull()).isTrue();
        assertThat(declined.at("/address").isNull()).isTrue();
    }

    @Test
    void nobodyInspectsTheirOwnCrop() throws Exception {
        String a = addListing(anil, 30, 2000);
        ok(anil, "POST", "/listings/" + a + "/inspection", null);
        inspector = anil;
        addRole(anil, "QUALITY_INSPECTOR");
        assertThat(call(anil, "POST", "/admin/inspections/" + a, Map.of("passed", true, "note", "Good"))).isEqualTo(409);
    }

    // Helpers ----------------------------------------------------------------------------------

    private UUID addUser(String name, int number, boolean farmer) {
        User user = new User();
        user.setUsername(name);
        user.setPhone("000000000" + number);
        user.setEmail(name + "@market.test");
        user.setPassword("-");
        db.persist(user);
        if (farmer) {
            Farmer f = new Farmer();
            f.setUser(user);
            f.setName(name);
            f.setVillage(village);
            db.persist(f);
        }
        db.flush();
        return user.getUserId();
    }

    /** The backend asks the database for the roles, not the login. */
    private void addRole(UUID user, String role) {
        db.createNativeQuery("""
                insert into user_roles (user_role_id, user_id, role_id, granted_at)
                select gen_random_uuid(), ?, role_id, now() from roles where name = ?""")
                .setParameter(1, user).setParameter(2, role).executeUpdate();
    }

    private Map<String, Object> listing(int quantity, int price) {
        return Map.of("cropId", rice.getId(), "quantity", quantity, "minOrderQuantity", 5, "price", price,
                "negotiable", true, "grade", "A", "organic", false, "availableFrom", LocalDate.now().toString());
    }

    private String addListing(UUID seller, int quantity, int price) throws Exception {
        return ok(seller, "POST", "/listings", listing(quantity, price)).at("/id").asText();
    }

    private Map<String, Object> quoteFor(int quantity) {
        return Map.of("cropId", rice.getId(), "stateId", state, "quantity", quantity);
    }

    private static Map<String, Object> line(String listing, int quantity, int price) {
        return Map.of("listingId", listing, "quantity", quantity, "price", price);
    }

    @SafeVarargs
    private static Map<String, Object> order(Map<String, Object>... lines) {
        return Map.of("lines", List.of(lines), "deliveryAddress", "1 Mill Road, Mallapur - 504001");
    }

    @SafeVarargs
    private String place(Map<String, Object>... lines) throws Exception {
        return ok(buyer, "POST", "/orders", order(lines)).asText();
    }

    private void pay(String order, String reference) throws Exception {
        ok(buyer, "POST", "/orders/" + order + "/payment", Map.of("reference", reference));
        String payment = ok(buyer, "GET", "/orders/" + order, null).at("/payment/id").asText();
        ok(admin, "POST", "/admin/payments/" + payment + "/confirm", null);
        assertThat(call(admin, "POST", "/admin/payments/" + payment + "/confirm", null)).isEqualTo(409);
    }

    private Map<String, Object> pickup() {
        return Map.of("pickupDate", LocalDate.now().plusDays(1).toString(), "vehicleNumber", "ts01ab1234",
                "driverName", "Ravi", "driverPhone", "9000000000");
    }

    /** A vehicle that farmers can book. */
    private String addVehicle(UUID driver) throws Exception {
        ok(driver, "PUT", "/services/mine", Map.of("name", "Fast Goods", "phone", "9000000001", "pincode", "504001", "radiusKm", 30));
        List<Map<String, Object>> slots = IntStream.rangeClosed(1, 7)
                .mapToObj(day -> Map.<String, Object>of("weekday", day, "start", "06:00", "end", "12:00")).toList();
        String offering = ok(driver, "PUT", "/services/mine/TRANSPORT", Map.of("licenceNumber", "RC-1", "document", PICTURE,
                "machines", 1, "slots", slots, "prices", List.of(Map.of("workCode", "TRANSPORT_AUTO", "price", 25, "maxLoad", 15))))
                .at("/offerings/0/id").asText();
        ok(admin, "POST", "/services/admin/offerings/" + offering + "/decision", Map.of("status", "APPROVED"));
        return offering;
    }

    private static Map<String, Object> transport(String offering, int inDays) {
        return Map.of("offeringId", offering, "workCode", "TRANSPORT_AUTO", "day", LocalDate.now().plusDays(inDays).toString(),
                "start", "06:00", "pincode", "504001", "place", "Near the temple",
                "trip", Map.of("toPincode", "504001", "toPlace", "1 Mill Road", "goods", "Rice", "loadQuintals", 10));
    }

    /** His part as the buyer sees it. */
    private JsonNode ofAnil(String order) throws Exception {
        for (JsonNode item : ok(buyer, "GET", "/orders/" + order, null).at("/items")) {
            if (item.at("/seller/id").asText().equals(anil.toString())) return item;
        }
        throw new AssertionError("No item of Anil");
    }

    private List<String> notices(UUID user) throws Exception {
        List<String> types = new ArrayList<>();
        ok(user, "GET", "/notifications", null).at("/items").forEach(n -> types.add(n.at("/type").asText()));
        return types;
    }

    private String itemOf(UUID seller, String order) throws Exception {
        return ok(seller, "GET", "/orders/" + order, null).at("/items/0/id").asText();
    }

    private void answer(UUID seller, String order, String action) throws Exception {
        ok(seller, "POST", "/orders/" + order + "/items/" + itemOf(seller, order) + "/" + action, null);
    }

    private String statusOf(String order) throws Exception {
        return ok(buyer, "GET", "/orders/" + order, null).at("/order/status").asText();
    }

    private BigDecimal left(String listing) throws Exception {
        return ok(buyer, "GET", "/listings/" + listing, null).at("/listing/quantity").decimalValue();
    }

    private JsonNode ok(UUID user, String method, String path, Object body) throws Exception {
        var response = send(user, method, path, body);
        assertThat(response.getStatus()).as(method + " " + path + ": " + response.getContentAsString()).isLessThan(300);
        return json.readTree(response.getContentAsString()).at("/response");
    }

    private int call(UUID user, String method, String path, Object body) throws Exception {
        return send(user, method, path, body).getStatus();
    }

    /** Clears the session around each call, so every request reads from the database as in real life. */
    private org.springframework.mock.web.MockHttpServletResponse send(UUID user, String method, String path, Object body) throws Exception {
        db.flush();
        db.clear();
        var call = request(HttpMethod.valueOf(method), (path.startsWith("/services") ? "/api" : "/api/market") + path);
        if (user != null) {
            call.header("Authorization", "Bearer " + jwtUtil.generateToken(user.toString(),
                    Set.of(user.equals(admin) ? "ADMIN" : user.equals(inspector) ? "QUALITY_INSPECTOR" : "FARMER"), 5));
        }
        if (body != null) {
            call.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        }
        var response = mockMvc.perform(call).andReturn().getResponse();
        db.flush();
        return response;
    }
}
