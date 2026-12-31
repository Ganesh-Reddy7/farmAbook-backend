package com.farmabook.farmAbook.booking;

import com.farmabook.farmAbook.cultivation.enums.Season;
import com.farmabook.farmAbook.common.util.FinancialYear;
import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;
import com.farmabook.farmAbook.cultivation.entity.ParcelCropCycle;
import com.farmabook.farmAbook.land.entity.Parcel;
import com.farmabook.farmAbook.booking.service.BookingExpiryJob;
import com.farmabook.farmAbook.common.security.JwtUtil;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * Services from the registration of a provider to the rating of a farmer, over HTTP.
 * Needs Postgres with the files in db/ up to 2027-01-10-services.sql applied. Everything is rolled back.
 */
@SpringBootTest(properties = {"mandi.feed.api-key=", "news.feed.enabled=false", "diesel.feed.url=", "pincode.api.url="})
@AutoConfigureMockMvc
@Transactional
class ServiceBookingFlowTest {

    private static final String GIDDALUR = "523357";
    private static final String KOMAROLU = "523373"; // about 20 km from there
    private static final String DELHI = "110001";
    private static final String PICTURE = "iVBORw0KGgo=";
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Kolkata"));
    private static final LocalDate DAY = TODAY.plusDays(3);

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper json;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private EntityManager db;
    @Autowired private UserService userService;
    @Autowired private BookingExpiryJob expiryJob;

    private UUID farmer;
    private UUID provider;
    private UUID admin;

    @BeforeEach
    void setUp() {
        farmer = user("Farmer", "0000000011", "FARMER");
        Farmer f = new Farmer();
        f.setUser(db.createQuery("from User where userId = :id", User.class).setParameter("id", farmer).getSingleResult());
        f.setName("Farmer");
        db.persist(f);
        provider = user("Provider", "0000000012", "SERVICE_PROVIDER");
        admin = user("Admin", "0000000013", "ADMIN");
        db.flush();
    }

    @Test
    void aProviderIsSeenOnlyAfterTheApproval() throws Exception {
        assertThat(ok(provider, "GET", "/mine", null).at("/exists").asBoolean()).isFalse();
        refused(409, provider, "PUT", "/mine/DRONE", offering(1, PICTURE));
        saveProfile(30);
        refused(409, provider, "PUT", "/mine/DRONE", offering(1, null));
        refused(409, provider, "PUT", "/mine/DRONE", offering(1, "bm8gcGljdHVyZQ=="));
        JsonNode mine = ok(provider, "PUT", "/mine/DRONE", offering(1, PICTURE));
        assertThat(mine.at("/offerings/0/status").asText()).isEqualTo("PENDING");
        assertThat(mine.at("/offerings/0/slots")).hasSize(14);
        assertThat(near(GIDDALUR, "")).isEmpty();

        String id = mine.at("/offerings/0/id").asText();
        refused(404, farmer, "GET", "/offerings/" + id, null);
        refused(403, farmer, "GET", "/admin/offerings", null);
        refused(403, provider, "POST", "/admin/offerings/" + id + "/decision", Map.of("status", "APPROVED"));
        assertThat(ok(admin, "GET", "/admin/offerings/" + id + "/document", null).at("/image").asText()).isEqualTo(PICTURE);
        refused(409, admin, "POST", "/admin/offerings/" + id + "/decision", Map.of("status", "REJECTED"));
        decide(id, "REJECTED");
        refused(404, admin, "GET", "/admin/offerings/" + id + "/document", null);
        refused(409, provider, "PUT", "/mine/DRONE", offering(1, null));
        ok(provider, "PUT", "/mine/DRONE", offering(1, PICTURE));
        decide(id, "APPROVED");
        assertThat(near(GIDDALUR, "")).hasSize(1);
        assertThat(ok(provider, "GET", "/notices", null).at("/items")).extracting(n -> n.at("/type").asText())
                .containsExactlyInAnyOrder("SERVICE_REJECTED", "SERVICE_APPROVED");

        // New prices count at once, another licence has to be checked again
        ok(provider, "PUT", "/mine/DRONE", offering(2, null));
        assertThat(near(GIDDALUR, "")).hasSize(1);
        Map<String, Object> other = offering(2, PICTURE);
        other.put("licenceNumber", "OTHER-1");
        ok(provider, "PUT", "/mine/DRONE", other);
        assertThat(near(GIDDALUR, "")).isEmpty();
        decide(id, "APPROVED");
        decide(id, "STOPPED");
        ok(provider, "PUT", "/mine/DRONE", offering(1, PICTURE));
        assertThat(ok(provider, "GET", "/mine", null).at("/offerings/0/status").asText()).isEqualTo("STOPPED");
    }

    @Test
    void theCostOfFinishedWorkIsInvestedOnce() throws Exception {
        String id = book(approved(1, 30), DAY, "06:00", "5").asText();
        String cycle = sownCrop(Season.RABI).toString();
        String add = "/api/investments?amount=2300";
        String ofBooking = "/api/investments/of-booking/" + id;
        Map<String, Object> cost = Map.of("cycleId", cycle, "bookingId", id, "description", "Pesticide spraying",
                "date", TODAY.toString(), "paid", true);
        ok(provider, "POST", "/bookings/" + id + "/accept", null);
        refused(409, farmer, "POST", add, cost);
        toDay(id, TODAY);
        ok(provider, "POST", "/bookings/" + id + "/complete", Map.of("quantity", 6, "amount", 2300, "paid", true));
        assertThat(ok(farmer, "GET", ofBooking, null)).isEmpty();

        String investment = ok(farmer, "POST", add, cost).at("/investmentId").asText();
        JsonNode found = ok(farmer, "GET", ofBooking, null).get(0);
        assertThat(found.at("/investmentId").asText()).isEqualTo(investment);
        assertThat(found.at("/bookingId").asText()).isEqualTo(id);
        assertThat(found.at("/amount").asDouble()).isEqualTo(2300);
        assertThat(found.at("/remainingAmount").asDouble()).isZero();
        assertThat(ok(provider, "GET", ofBooking, null)).as("only for the farmer").isEmpty();
        refused(409, farmer, "POST", add, cost);

        ok(farmer, "DELETE", "/api/investments/" + investment, null);
        assertThat(ok(farmer, "GET", ofBooking, null)).isEmpty();
        ok(farmer, "POST", add, cost);

        Map<String, Object> unknown = new HashMap<>(cost);
        unknown.put("bookingId", UUID.randomUUID());
        refused(404, farmer, "POST", add, unknown);
    }

    @Test
    void oneCostIsSplitOverSeveralCrops() throws Exception {
        String id = book(approved(1, 30), DAY, "06:00", "5").asText();
        String first = sownCrop(Season.RABI).toString();
        String second = sownCrop(Season.KHARIF).toString();
        String add = "/api/investments/split";
        Map<String, Object> cost = new HashMap<>(Map.of("description", "Pesticide spraying", "date", TODAY.toString(),
                "paid", false, "bookingId", id, "shares", List.of(
                        Map.of("cycleId", first, "amount", 1500.5), Map.of("cycleId", second, "amount", 800))));
        ok(provider, "POST", "/bookings/" + id + "/accept", null);
        refused(409, farmer, "POST", add, cost);
        toDay(id, TODAY);
        ok(provider, "POST", "/bookings/" + id + "/complete", Map.of("quantity", 6, "amount", 2300.5, "paid", false));

        assertThat(ok(farmer, "POST", add, cost)).hasSize(2);
        JsonNode found = ok(farmer, "GET", "/api/investments/of-booking/" + id, null);
        assertThat(found).extracting(i -> i.at("/cycleId").asText()).containsExactly(first, second);
        assertThat(found).extracting(i -> i.at("/amount").asDouble()).containsExactly(1500.5, 800.0);
        assertThat(found).extracting(i -> i.at("/remainingAmount").asDouble()).containsExactly(1500.5, 800.0);
        refused(409, farmer, "POST", add, cost);
        refused(409, farmer, "POST", "/api/investments?amount=5", Map.of("cycleId", first, "bookingId", id));

        // Also without a booking, as often as needed
        cost.remove("bookingId");
        ok(farmer, "POST", add, cost);
        ok(farmer, "POST", add, cost);
        db.flush();
        db.clear();
        assertThat(db.createQuery("select totalInvestment from ParcelCropCycle where cycleId = :id", java.math.BigDecimal.class)
                .setParameter("id", UUID.fromString(first)).getSingleResult()).isEqualByComparingTo("4501.5");

        cost.put("shares", List.of(Map.of("cycleId", first, "amount", 5), Map.of("cycleId", first, "amount", 5)));
        refused(409, farmer, "POST", add, cost);
        cost.put("shares", List.of(Map.of("cycleId", first, "amount", 5)));
        refused(400, farmer, "POST", add, cost);
        cost.put("shares", List.of(Map.of("cycleId", first, "amount", 5), Map.of("cycleId", second, "amount", 0)));
        refused(400, farmer, "POST", add, cost);
    }

    private UUID sownCrop(Season season) {
        Parcel parcel = new Parcel();
        parcel.setFarmer(db.createQuery("from Farmer where user.userId = :id", Farmer.class)
                .setParameter("id", farmer).getSingleResult());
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

    @Test
    void isFoundOnlyWhereTheProviderTravels() throws Exception {
        approved(1, 30);
        JsonNode card = near(KOMAROLU, "").get(0);
        assertThat(card.at("/distanceKm").asInt()).isBetween(5, 30);
        assertThat(card.at("/price").decimalValue()).isEqualByComparingTo("400");
        assertThat(card.at("/nextFree").asText()).isIn(TODAY.toString(), TODAY.plusDays(1).toString());
        assertThat(near(KOMAROLU, "&work=DRONE_PESTICIDE&sort=CHEAPEST&day=" + DAY)).hasSize(1);
        assertThat(near(KOMAROLU, "&work=DRONE_SURVEY")).isEmpty();
        assertThat(near(DELHI, "")).isEmpty();
        refused(409, farmer, "GET", "/providers?type=DRONE&pincode=999999", null);

        saveProfile(1);
        assertThat(near(KOMAROLU, "")).isEmpty();
        assertThat(near(GIDDALUR, "")).hasSize(1);
        ok(provider, "POST", "/mine/DRONE/open", Map.of("open", false));
        assertThat(near(GIDDALUR, "")).isEmpty();
    }

    @Test
    void aBookingFromRequestToRating() throws Exception {
        String offering = approved(1, 30);
        String id = book(offering, DAY, "06:00", "5").asText();
        assertThat(near(GIDDALUR, "&day=" + DAY).size()).isEqualTo(1);
        JsonNode slots = slots(offering, DAY);
        assertThat(slots.at("/0/free").asInt()).isZero();
        assertThat(slots.at("/1/free").asInt()).isEqualTo(1);
        JsonNode request = ok(provider, "GET", "/bookings?side=PROVIDER&status=REQUESTED", null).at("/items/0");
        assertThat(request.at("/person").asText()).isEqualTo("Farmer");
        assertThat(request.at("/phone").asText()).isEqualTo("0000000011");
        assertThat(request.at("/amount").decimalValue()).isEqualByComparingTo("2000");
        assertThat(request.at("/workName").asText()).isEqualTo("Pesticide spraying");

        refused(404, farmer, "POST", "/bookings/" + id + "/accept", null);
        refused(404, admin, "GET", "/bookings/" + id, null);
        ok(provider, "POST", "/bookings/" + id + "/accept", null);
        refused(409, provider, "POST", "/bookings/" + id + "/accept", null);
        refused(409, provider, "POST", "/bookings/" + id + "/start", null);
        toDay(id, TODAY);
        ok(provider, "POST", "/bookings/" + id + "/start", null);
        refused(409, farmer, "POST", "/bookings/" + id + "/cancel", Map.of("reason", "PLAN_CHANGED"));
        ok(provider, "POST", "/bookings/" + id + "/complete", Map.of("quantity", 6, "amount", 2300, "paid", false));
        JsonNode summary = ok(provider, "GET", "/summary", null).at("/provider");
        assertThat(summary.at("/jobsThisMonth").asInt()).isEqualTo(1);
        assertThat(summary.at("/unpaidThisMonth").decimalValue()).isEqualByComparingTo("2300");
        ok(provider, "POST", "/bookings/" + id + "/paid", null);
        refused(409, provider, "POST", "/bookings/" + id + "/paid", null);

        ok(farmer, "POST", "/bookings/" + id + "/rating", Map.of("stars", 4, "comment", "On time"));
        refused(409, farmer, "POST", "/bookings/" + id + "/rating", Map.of("stars", 5));
        JsonNode detail = ok(farmer, "GET", "/bookings/" + id, null);
        assertThat(detail.at("/steps")).extracting(s -> s.at("/type").asText())
                .containsExactly("REQUESTED", "ACCEPTED", "STARTED", "COMPLETED", "PAID", "RATED");
        assertThat(detail.at("/review/stars").asInt()).isEqualTo(4);
        JsonNode page = ok(farmer, "GET", "/offerings/" + offering + "?pincode=" + KOMAROLU, null);
        assertThat(page.at("/rating").decimalValue()).isEqualByComparingTo("4");
        assertThat(page.at("/jobsDone").asInt()).isEqualTo(1);
        assertThat(page.at("/reaches").asBoolean()).isTrue();
        assertThat(ok(farmer, "GET", "/summary", null).at("/unread").asInt()).isEqualTo(4);
        ok(farmer, "POST", "/notices/read", null);
        assertThat(ok(farmer, "GET", "/summary", null).at("/unread").asInt()).isZero();
    }

    @Test
    void refusesWhatCannotBeBooked() throws Exception {
        String offering = approved(1, 30);
        assertThat(tryToBook(farmer, offering, DAY, "06:30", "5", GIDDALUR)).isEqualTo(409);
        assertThat(tryToBook(farmer, offering, TODAY.minusDays(1), "06:00", "5", GIDDALUR)).isEqualTo(409);
        assertThat(tryToBook(farmer, offering, DAY, "06:00", "0.5", GIDDALUR)).as("below the least").isEqualTo(409);
        assertThat(tryToBook(farmer, offering, DAY, "06:00", "21", GIDDALUR)).as("above the most").isEqualTo(409);
        assertThat(tryToBook(farmer, offering, DAY, "06:00", "-1", GIDDALUR)).isEqualTo(400);
        assertThat(tryToBook(farmer, offering, DAY, "06:00", "5", DELHI)).isEqualTo(409);
        assertThat(tryToBook(provider, offering, DAY, "06:00", "5", GIDDALUR)).as("no farmer").isEqualTo(404);
        ok(provider, "POST", "/mine/days-off", Map.of("day", DAY.toString(), "off", true));
        assertThat(tryToBook(farmer, offering, DAY, "06:00", "5", GIDDALUR)).isEqualTo(409);
        ok(provider, "POST", "/mine/days-off", Map.of("day", DAY.toString(), "off", false));
        book(offering, DAY, "06:00", "5");
        refused(409, provider, "POST", "/mine/days-off", Map.of("day", DAY.toString(), "off", true));
        assertThat(tryToBook(farmer, offering, DAY, "06:00", "5", GIDDALUR)).isEqualTo(409);
        for (int i = 1; i <= 4; i++) book(offering, DAY.plusDays(i), "06:00", "5");
        assertThat(tryToBook(farmer, offering, DAY.plusDays(5), "06:00", "5", GIDDALUR)).as("too many").isEqualTo(409);
    }

    @Test
    void farmersShareAGroupOfWorkers() throws Exception {
        saveProfile(30);
        Map<String, Object> group = new HashMap<>(Map.of("licenceNumber", "1234 5678 9012", "document", PICTURE,
                "machines", 10, "prices", List.of(Map.of("workCode", "WORKERS_WEEDING", "price", 500, "minQuantity", 2)),
                "slots", IntStream.rangeClosed(1, 7).mapToObj(d -> Map.of("weekday", d, "start", "08:00", "end", "17:00")).toList()));
        refused(409, provider, "PUT", "/mine/WORKERS", group);
        group.put("adultsOnly", true);
        JsonNode mine = ok(provider, "PUT", "/mine/WORKERS", group).at("/offerings/0");
        assertThat(mine.at("/licenceNumber").asText()).as("no whole Aadhaar number").isEqualTo("XXXX-9012");
        String offering = mine.at("/id").asText();
        decide(offering, "APPROVED");
        group.putAll(Map.of("licenceNumber", "XXXX-9012", "machines", 12));
        group.remove("document");
        assertThat(ok(provider, "PUT", "/mine/WORKERS", group).at("/offerings/0/status").asText()).isEqualTo("APPROVED");

        Map<String, Object> wish = new HashMap<>(Map.of("offeringId", offering, "workCode", "WORKERS_WEEDING",
                "day", DAY.toString(), "start", "08:00", "pincode", GIDDALUR, "place", "Near the temple"));
        refused(409, farmer, "POST", "/bookings", wish);
        wish.putAll(Map.of("workers", 1, "days", 3));
        refused(409, farmer, "POST", "/bookings", wish);
        wish.put("workers", 13);
        refused(409, farmer, "POST", "/bookings", wish);
        wish.putAll(Map.of("workers", 8, "days", 8));
        refused(400, farmer, "POST", "/bookings", wish);
        wish.put("days", 3);
        String id = ok(farmer, "POST", "/bookings", wish).asText();
        JsonNode booking = ok(farmer, "GET", "/bookings/" + id, null).at("/booking");
        assertThat(booking.at("/quantity").asInt()).isEqualTo(24);
        assertThat(booking.at("/amount").asInt()).isEqualTo(12000);
        assertThat(List.of(booking.at("/workers").asInt(), booking.at("/days").asInt())).containsExactly(8, 3);
        assertThat(slots(offering, DAY.plusDays(2)).at("/0/free").asInt()).isEqualTo(4);
        assertThat(slots(offering, DAY.plusDays(3)).at("/0/free").asInt()).isEqualTo(12);
        refused(409, provider, "POST", "/mine/days-off", Map.of("day", DAY.plusDays(2).toString(), "off", true));
        wish.putAll(Map.of("workers", 2, "day", DAY.plusDays(2).toString()));
        refused(409, farmer, "POST", "/bookings", wish); // the same farmer at the same time

        ok(farmer, "POST", "/bookings/" + id + "/move", Map.of("day", DAY.plusDays(1).toString(), "start", "08:00"));
        assertThat(slots(offering, DAY).at("/0/free").asInt()).isEqualTo(12);
        assertThat(slots(offering, DAY.plusDays(3)).at("/0/free").asInt()).isEqualTo(4);
        ok(provider, "POST", "/bookings/" + id + "/accept", null);
        toDay(id, TODAY.minusDays(1)); // began yesterday and goes on
        assertThat(ok(provider, "GET", "/summary", null).at("/provider/today").asInt()).isEqualTo(1);
        ok(provider, "POST", "/bookings/" + id + "/start", null);
        ok(provider, "POST", "/bookings/" + id + "/complete", Map.of("quantity", 22, "amount", 11000, "paid", true));
        assertThat(ok(farmer, "GET", "/bookings/" + id, null).at("/booking/finalQuantity").asInt()).isEqualTo(22);
    }

    @Test
    void goodsAreTakenSomewhereByTheKm() throws Exception {
        saveProfile(30);
        Map<String, Object> price = new HashMap<>(Map.of("workCode", "TRANSPORT_MINI", "price", 25, "minCharge", 800, "maxQuantity", 3000));
        Map<String, Object> vehicle = new HashMap<>(offering(1, PICTURE));
        vehicle.put("prices", List.of(price));
        refused(409, provider, "PUT", "/mine/TRANSPORT", vehicle); // the largest load is missing
        price.put("maxLoad", 15);
        String offering = ok(provider, "PUT", "/mine/TRANSPORT", vehicle).at("/offerings/0/id").asText();
        decide(offering, "APPROVED");

        Map<String, Object> trip = new HashMap<>(Map.of("toPincode", KOMAROLU, "toPlace", "Market yard", "goods", "Chilli", "loadQuintals", 16));
        Map<String, Object> wish = new HashMap<>(Map.of("offeringId", offering, "workCode", "TRANSPORT_MINI",
                "day", DAY.toString(), "start", "06:00", "pincode", GIDDALUR, "place", "Near the temple"));
        refused(409, farmer, "POST", "/bookings", wish); // no trip
        wish.put("trip", trip);
        refused(409, farmer, "POST", "/bookings", wish); // too heavy
        trip.put("loadQuintals", 12);
        trip.put("toPincode", "12");
        refused(400, farmer, "POST", "/bookings", wish);
        trip.put("toPincode", KOMAROLU);
        String id = ok(farmer, "POST", "/bookings", wish).asText();
        JsonNode booking = ok(provider, "GET", "/bookings?side=PROVIDER", null).at("/items/0");
        assertThat(booking.at("/quantity").asInt()).as("estimated").isBetween(7, 40);
        assertThat(booking.at("/amount").asInt()).as("the lowest charge").isBetween(800, 1000);
        assertThat(booking.at("/trip/toPlace").asText()).isEqualTo("Market yard");
        assertThat(booking.at("/trip/goods").asText()).isEqualTo("Chilli");
        assertThat(booking.at("/trip/minCharge").asInt()).isEqualTo(800);

        trip.put("toPincode", DELHI); // the radius counts only for the loading place
        wish.putAll(Map.of("day", DAY.plusDays(1).toString(), "quantity", 1900));
        id = ok(farmer, "POST", "/bookings", wish).asText();
        assertThat(ok(farmer, "GET", "/bookings/" + id, null).at("/booking/amount").asInt()).isEqualTo(47500);
        assertThat(ok(farmer, "GET", "/bookings?side=FARMER", null).at("/items")).hasSize(2);
    }

    @Test
    void closedBookingsGiveTheirTimeBack() throws Exception {
        String offering = approved(1, 30);
        String id = book(offering, DAY, "06:00", "5").asText();
        refused(409, provider, "POST", "/bookings/" + id + "/decline", Map.of("reason", "PLAN_CHANGED"));
        refused(409, provider, "POST", "/bookings/" + id + "/decline", Map.of("reason", "FARMER_NOT_THERE"));
        ok(provider, "POST", "/bookings/" + id + "/decline", Map.of("reason", "MACHINE_BROKEN", "note", "Motor"));
        JsonNode declined = ok(farmer, "GET", "/bookings/" + id, null).at("/booking");
        assertThat(declined.at("/reason").asText()).isEqualTo("MACHINE_BROKEN");
        assertThat(declined.at("/phone").isNull()).as("no phone after the end").isTrue();
        assertThat(slots(offering, DAY).at("/0/free").asInt()).isEqualTo(1);

        id = book(offering, DAY, "06:00", "5").asText();
        ok(provider, "POST", "/bookings/" + id + "/accept", null);
        ok(farmer, "POST", "/bookings/" + id + "/move", Map.of("day", DAY.plusDays(1).toString(), "start", "16:00"));
        assertThat(ok(farmer, "GET", "/bookings/" + id, null).at("/booking/status").asText()).isEqualTo("REQUESTED");
        assertThat(slots(offering, DAY).at("/0/free").asInt()).isEqualTo(1);
        assertThat(slots(offering, DAY.plusDays(1)).at("/1/free").asInt()).isZero();

        db.createNativeQuery("UPDATE service_bookings SET answer_by = now() - interval '1 day' WHERE id = :id")
                .setParameter("id", UUID.fromString(id)).executeUpdate();
        db.clear();
        refused(409, provider, "POST", "/bookings/" + id + "/accept", null);
        expiryJob.expire();
        assertThat(ok(farmer, "GET", "/bookings/" + id, null).at("/booking/status").asText()).isEqualTo("EXPIRED");

        id = book(offering, DAY, "06:00", "5").asText();
        db.createQuery("update User set isActive = false where userId = :id").setParameter("id", provider).executeUpdate();
        db.clear();
        expiryJob.expire();
        assertThat(ok(farmer, "GET", "/bookings/" + id, null).at("/booking/status").asText()).isEqualTo("CANCELLED");
        assertThat(near(GIDDALUR, "")).isEmpty();
    }

    @Test
    void phonesLearnOnlyWhatIsNew() throws Exception {
        String offering = approved(1, 30);
        JsonNode first = ok(farmer, "GET", "/notices/new", null);
        assertThat(first.at("/count").asInt()).isZero();
        String id = book(offering, DAY, "06:00", "5").asText();
        ok(provider, "POST", "/bookings/" + id + "/accept", null);
        JsonNode news = ok(farmer, "GET", "/notices/new?since=" + first.at("/until").asText(), null);
        assertThat(news.at("/count").asInt()).isEqualTo(1);
        assertThat(news.at("/newest/type").asText()).isEqualTo("ACCEPTED");
        assertThat(news.at("/newest/side").asText()).isEqualTo("FARMER");
        assertThat(ok(farmer, "GET", "/notices/new?since=" + news.at("/until").asText(), null).at("/count").asInt()).isZero();
    }

    @Test
    void aFarmerBecomesAProviderWithTheProfile() throws Exception {
        assertThat(ok(farmer, "GET", "/summary", null).at("/provider").isNull()).isTrue();
        ok(farmer, "PUT", "/mine", profile(20));
        db.flush();
        assertThat(db.createNativeQuery("""
                SELECT r.name FROM user_roles ur JOIN roles r ON r.role_id = ur.role_id WHERE ur.user_id = :id""")
                .setParameter("id", farmer).getResultList()).asList().contains("FARMER", "SERVICE_PROVIDER");
    }

    // Helpers ----------------------------------------------------------------------------------

    private UUID user(String name, String phone, String role) {
        User u = new User();
        u.setUsername(name);
        u.setPhone(phone);
        u.setEmail(name.toLowerCase() + "@services.test");
        u.setPassword("-");
        db.persist(u);
        userService.assignRole(u, role);
        return u.getUserId();
    }

    private static Map<String, Object> profile(int radius) {
        return Map.of("name", "Sky Farm", "phone", "9000000001", "pincode", GIDDALUR, "radiusKm", radius);
    }

    private void saveProfile(int radius) throws Exception {
        ok(provider, "PUT", "/mine", profile(radius));
    }

    /** Every day 6 to 8 and 16 to 18, pesticide for 400 and sowing for 500 per acre. */
    private static Map<String, Object> offering(int machines, String document) {
        List<Map<String, Object>> slots = new ArrayList<>();
        for (int day = 1; day <= 7; day++) {
            slots.add(Map.of("weekday", day, "start", "06:00", "end", "08:00"));
            slots.add(Map.of("weekday", day, "start", "16:00", "end", "18:00"));
        }
        Map<String, Object> offering = new HashMap<>(Map.of("licenceNumber", "RPC-1", "machines", machines, "slots", slots,
                "prices", List.of(Map.of("workCode", "DRONE_PESTICIDE", "price", 400, "minQuantity", 1, "maxQuantity", 20),
                        Map.of("workCode", "DRONE_SOWING", "price", 500))));
        offering.put("document", document);
        return offering;
    }

    private String approved(int machines, int radius) throws Exception {
        saveProfile(radius);
        String id = ok(provider, "PUT", "/mine/DRONE", offering(machines, PICTURE)).at("/offerings/0/id").asText();
        decide(id, "APPROVED");
        return id;
    }

    private void decide(String id, String status) throws Exception {
        ok(admin, "POST", "/admin/offerings/" + id + "/decision", Map.of("status", status, "note", "Test"));
    }

    private JsonNode near(String pincode, String more) throws Exception {
        List<JsonNode> own = new ArrayList<>();
        ok(farmer, "GET", "/providers?type=DRONE&pincode=" + pincode + more, null).at("/items").forEach(own::add);
        own.removeIf(card -> !card.at("/name").asText().equals("Sky Farm"));
        return json.valueToTree(own);
    }

    private JsonNode slots(String offering, LocalDate day) throws Exception {
        for (JsonNode d : ok(farmer, "GET", "/offerings/" + offering + "/slots", null)) {
            if (d.at("/day").asText().equals(day.toString())) return d.at("/slots");
        }
        throw new AssertionError("No times on " + day);
    }

    private static Map<String, Object> booking(String offering, LocalDate day, String start, String quantity, String pincode) {
        return Map.of("offeringId", offering, "workCode", "DRONE_PESTICIDE", "quantity", quantity, "day", day.toString(),
                "start", start, "pincode", pincode, "place", "Near the temple");
    }

    private JsonNode book(String offering, LocalDate day, String start, String quantity) throws Exception {
        return ok(farmer, "POST", "/bookings", booking(offering, day, start, quantity, GIDDALUR));
    }

    private int tryToBook(UUID as, String offering, LocalDate day, String start, String quantity, String pincode) throws Exception {
        return send(as, "POST", "/bookings", booking(offering, day, start, quantity, pincode)).getStatus();
    }

    private void toDay(String booking, LocalDate day) {
        db.flush();
        db.createNativeQuery("UPDATE service_bookings SET day = :day WHERE id = :id")
                .setParameter("day", day).setParameter("id", UUID.fromString(booking)).executeUpdate();
        db.clear();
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
        var request = request(HttpMethod.valueOf(method), path.startsWith("/api") ? path : "/api/services" + path)
                .header("Authorization", "Bearer " + token(as)).contentType(MediaType.APPLICATION_JSON);
        if (body != null) request.content(json.writeValueAsString(body));
        MockHttpServletResponse response = mockMvc.perform(request).andReturn().getResponse();
        db.flush();
        db.clear();
        return response;
    }

    private String token(UUID as) {
        String role = as.equals(admin) ? "ADMIN" : as.equals(provider) ? "SERVICE_PROVIDER" : "FARMER";
        return jwtUtil.generateToken(as.toString(), Set.of(role), 5);
    }
}
