package com.farmabook.farmAbook.livestock;

import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;
import com.farmabook.farmAbook.common.security.JwtUtil;
import com.farmabook.farmAbook.common.util.FinancialYear;
import com.farmabook.farmAbook.cultivation.entity.ParcelCropCycle;
import com.farmabook.farmAbook.cultivation.enums.Season;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.repository.FarmerRepository;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.identity.repository.UserRepository;
import com.farmabook.farmAbook.identity.service.UserService;
import com.farmabook.farmAbook.land.entity.Parcel;
import com.farmabook.farmAbook.livestock.service.LivestockEndService;
import com.farmabook.farmAbook.livestock.service.LivestockJob;
import com.farmabook.farmAbook.livestock.service.RequestService;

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
 * Selling and looking for animals, over HTTP.
 * Needs Postgres with the files in db/ up to 2027-01-26-livestock-ratings.sql applied. Everything is rolled back.
 */
@SpringBootTest(properties = {"mandi.feed.api-key=", "news.feed.enabled=false", "diesel.feed.url=", "pincode.api.url="})
@AutoConfigureMockMvc
@Transactional
class LivestockFlowTest {

    private static final String GIDDALUR = "523357";
    private static final String KOMAROLU = "523373"; // about 20 km from there
    private static final String PICTURE = "iVBORw0KGgo=";
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Kolkata"));

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper json;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private EntityManager db;
    @Autowired private UserService userService;
    @Autowired private UserRepository userRepository;
    @Autowired private FarmerRepository farmerRepository;
    @Autowired private LivestockJob job;
    @Autowired private LivestockEndService endService;
    @Autowired private RequestService requestService;

    private UUID seller;
    private UUID buyer;
    private UUID other;
    private UUID admin;

    @BeforeEach
    void setUp() {
        seller = user("Seller", "0000000031", "FARMER");
        buyer = user("Buyer", "0000000032", "BUYER"); // no farmer
        other = user("Other", "0000000033", "FARMER");
        admin = user("Admin", "0000000034", "ADMIN");
        db.flush();
    }

    private UUID user(String name, String phone, String role) {
        User u = new User();
        u.setUsername(name);
        u.setPhone(phone);
        u.setEmail(name.toLowerCase() + "@livestock.test");
        u.setPassword("-");
        db.persist(u);
        userService.assignRole(u, role);
        return u.getUserId();
    }

    private static Map<String, Object> buffalo() {
        return new HashMap<>(Map.ofEntries(Map.entry("kindCode", "BUFFALO"), Map.entry("breedCode", "BUFFALO_MURRAH"),
                Map.entry("sex", "FEMALE"), Map.entry("ageMonths", 48), Map.entry("quantity", 1),
                Map.entry("price", 85000), Map.entry("priceFor", "EACH"), Map.entry("negotiable", true),
                Map.entry("milkLitres", 12), Map.entry("calvings", 2), Map.entry("withCalf", true),
                Map.entry("earTag", "123456789012"), Map.entry("vaccinated", true), Map.entry("description", "calm xq"),
                Map.entry("pincode", GIDDALUR), Map.entry("place", "Near the temple"), Map.entry("confirmed", true)));
    }

    private static Map<String, Object> hens() {
        Map<String, Object> hens = with(with(with(buffalo(), "kindCode", "HEN"), "breedCode", "HEN_ASEEL"), "sex", "MIXED");
        hens.putAll(Map.of("quantity", 20, "price", 400, "ageMonths", 5, "raisedFor", "BOTH"));
        return hens;
    }

    private static Map<String, Object> wantsBuffalo() {
        return new HashMap<>(Map.of("kindCode", "BUFFALO", "breedCode", "BUFFALO_MURRAH", "sex", "FEMALE", "quantity", 1,
                "maxPrice", 90000, "minMilk", 10, "radiusKm", 50, "note", "For my dairy", "pincode", KOMAROLU));
    }

    private static Map<String, Object> with(Map<String, Object> map, String key, Object value) {
        Map<String, Object> copy = new HashMap<>(map);
        copy.put(key, value);
        return copy;
    }

    private String sell(Map<String, Object> animal) throws Exception {
        return ok(seller, "POST", "/animals", animal).asText();
    }

    private String ask(UUID as, String animal, Map<String, Object> body) throws Exception {
        return ok(as, "POST", "/animals/" + animal + "/requests", body).asText();
    }

    private void step(UUID as, String request, String step, Object body) throws Exception {
        ok(as, "POST", "/requests/" + request + "/" + step, body);
    }

    private JsonNode detail(UUID as, String id) throws Exception {
        return ok(as, "GET", "/requests/" + id, null);
    }

    private String status(UUID as, String id) throws Exception {
        return detail(as, id).at("/request/status").asText();
    }

    private JsonNode find(UUID as, String more) throws Exception {
        return ok(as, "GET", "/animals?text=xq&pincode=" + KOMAROLU + more, null).at("/items");
    }

    private List<String> notices(UUID as) throws Exception {
        return ok(as, "GET", "/notices", null).at("/items").findValuesAsText("type");
    }

    private void sql(String sql, String id) {
        db.flush();
        db.createNativeQuery(sql).setParameter("id", UUID.fromString(id)).executeUpdate();
        db.clear();
    }

    // Selling and finding ----------------------------------------------------------------------

    @Test
    void kindsSayWhatTheFormAsksFor() throws Exception {
        JsonNode kinds = ok(buyer, "GET", "/kinds", null);
        assertThat(kinds.findValuesAsText("code")).contains("COW", "BUFFALO", "OX", "HEN", "COW_ONGOLE");
        assertThat(kinds.at("/0/fixedSex").asText()).isEqualTo("FEMALE");
        assertThat(kinds.at("/0/breeds/0/name").asText()).isEqualTo("Local");
    }

    @Test
    void othersFindAnAnimalNearThem() throws Exception {
        sell(buffalo());
        JsonNode found = find(buyer, "");
        assertThat(found).hasSize(1);
        assertThat(found.at("/0/kindName").asText()).isEqualTo("Buffalo");
        assertThat(found.at("/0/breedName").asText()).isEqualTo("Murrah");
        assertThat(found.at("/0/distanceKm").asInt()).isBetween(10, 35);
        assertThat(found.at("/0/expiresOn").asText()).isEqualTo(TODAY.plusDays(30).toString());

        assertThat(find(seller, "")).isEmpty();
        assertThat(find(buyer, "&radius=5")).isEmpty();
        assertThat(find(buyer, "&kind=COW")).isEmpty();
        assertThat(find(buyer, "&kind=BUFFALO&breed=BUFFALO_MURRAH&sex=FEMALE&minMilk=12&maxPrice=85000")).hasSize(1);
        assertThat(find(buyer, "&breed=BUFFALO_SURTI")).isEmpty();
        assertThat(find(buyer, "&sex=MALE")).isEmpty();
        assertThat(find(buyer, "&minMilk=12.5")).isEmpty();
        assertThat(find(buyer, "&maxPrice=84999")).isEmpty();
        assertThat(ok(buyer, "GET", "/animals?text=murrah buff&pincode=" + KOMAROLU, null).at("/items")).isNotEmpty();
    }

    @Test
    void thePriceOfAGroupIsComparedByAnimal() throws Exception {
        sell(buffalo());
        Map<String, Object> pair = with(with(with(buffalo(), "quantity", 2), "price", 120000), "priceFor", "ALL");
        sell(with(pair, "milkLitres", 15));
        assertThat(find(buyer, "&maxPrice=60000")).hasSize(1);
        assertThat(find(buyer, "&sort=CHEAPEST").at("/0/price").asInt()).isEqualTo(120000);
        assertThat(find(buyer, "&sort=MOST_MILK").at("/0/milkLitres").asInt()).isEqualTo(15);
        assertThat(find(buyer, "&sort=NEWEST")).hasSize(2);
    }

    @Test
    void whatDoesNotFitTheKindIsIgnored() throws Exception {
        String ox = sell(with(with(with(buffalo(), "kindCode", "OX"), "breedCode", "OX_ONGOLE"), "trained", true));
        JsonNode detail = ok(buyer, "GET", "/animals/" + ox, null);
        assertThat(detail.at("/animal/sex").asText()).isEqualTo("MALE");
        assertThat(detail.at("/animal/milkLitres").isNull()).isTrue();
        assertThat(detail.at("/animal/withCalf").asBoolean()).isFalse();
        assertThat(detail.at("/trained").asBoolean()).isTrue();
        assertThat(detail.at("/rearingOnly").asBoolean()).isTrue();

        refused(404, seller, "POST", "/animals", with(buffalo(), "breedCode", "COW_GIR"));
        refused(404, seller, "POST", "/animals", with(buffalo(), "kindCode", "TIGER"));
        refused(409, seller, "POST", "/animals", with(buffalo(), "sex", "MIXED"));
        refused(400, seller, "POST", "/animals", with(buffalo(), "earTag", "12"));
        refused(400, seller, "POST", "/animals", with(buffalo(), "confirmed", false));
    }

    @Test
    void phonePlaceAndEarTagStayHiddenUntilTheSellerAgrees() throws Exception {
        String animal = sell(buffalo());
        String[] hidden = {"temple", "0000000031", "123456789012"};
        JsonNode detail = ok(buyer, "GET", "/animals/" + animal, null);
        assertThat(detail.toString()).doesNotContain(hidden);
        assertThat(detail.at("/hasEarTag").asBoolean()).isTrue();
        assertThat(ok(seller, "GET", "/animals/" + animal, null).toString()).contains("temple", "123456789012");

        String request = ask(buyer, animal, Map.of("quantity", 1, "amount", 80000, "note", "Can I come on Sunday?"));
        assertThat(detail(buyer, request).toString()).doesNotContain(hidden);
        assertThat(detail(seller, request).toString()).doesNotContain("0000000032");
        assertThat(detail(seller, request).at("/request/amount").asInt()).isEqualTo(80000);
        assertThat(detail(seller, request).at("/request/toAnswer").asBoolean()).isTrue();
        assertThat(ok(seller, "GET", "/summary", null).at("/toAnswer").asInt()).isEqualTo(1);
        refused(404, other, "GET", "/requests/" + request, null);
        refused(404, buyer, "POST", "/requests/" + request + "/accept", null);

        step(seller, request, "accept", null);
        assertThat(detail(buyer, request).toString()).contains(hidden);
        assertThat(ok(buyer, "GET", "/animals/" + animal, null).at("/earTag").asText()).isEqualTo("123456789012");
        assertThat(detail(seller, request).at("/request/phone").asText()).isEqualTo("0000000032");

        // Who cancels no longer sees them
        step(buyer, request, "cancel", Map.of("note", "Too far"));
        assertThat(detail(buyer, request).toString()).doesNotContain(hidden);
        assertThat(notices(seller)).containsExactlyInAnyOrder("REQUESTED", "CANCELLED");
    }

    @Test
    void photosAndChangesAreOnlyForTheOwner() throws Exception {
        String animal = sell(buffalo());
        refused(409, seller, "POST", "/animals/" + animal + "/photos", Map.of("image", "bm8="));
        refused(404, buyer, "POST", "/animals/" + animal + "/photos", Map.of("image", PICTURE));
        String first = ok(seller, "POST", "/animals/" + animal + "/photos", Map.of("image", PICTURE)).asText();
        for (int i = 0; i < 4; i++) ok(seller, "POST", "/animals/" + animal + "/photos", Map.of("image", PICTURE));
        refused(409, seller, "POST", "/animals/" + animal + "/photos", Map.of("image", PICTURE));
        assertThat(find(buyer, "").at("/0/photoId").asText()).isEqualTo(first);
        assertThat(ok(buyer, "GET", "/photos/" + first, null).at("/image").asText()).isEqualTo(PICTURE);
        ok(seller, "DELETE", "/animals/" + animal + "/photos/" + first, null);

        refused(404, buyer, "PUT", "/animals/" + animal, buffalo());
        refused(404, buyer, "POST", "/animals/" + animal + "/renew", null);
        refused(403, seller, "POST", "/animals/" + animal + "/status", Map.of("status", "REMOVED"));
        ok(seller, "POST", "/animals/" + animal + "/status", Map.of("status", "PAUSED"));
        assertThat(find(buyer, "")).isEmpty();
        refused(404, buyer, "GET", "/animals/" + animal, null);
        refused(409, buyer, "POST", "/animals/" + animal + "/requests", Map.of("quantity", 1));
        ok(seller, "POST", "/animals/" + animal + "/status", Map.of("status", "ACTIVE"));
        ok(seller, "PUT", "/animals/" + animal, with(buffalo(), "price", 70000));
        assertThat(find(buyer, "").at("/0/price").asInt()).isEqualTo(70000);
    }

    // Requests ---------------------------------------------------------------------------------

    @Test
    void sellingItClosesTheOtherRequests() throws Exception {
        String animal = sell(buffalo());
        String first = ask(buyer, animal, Map.of("quantity", 1));
        String second = ask(other, animal, Map.of("quantity", 1));
        refused(409, buyer, "POST", "/animals/" + animal + "/requests", Map.of("quantity", 1));
        refused(409, seller, "POST", "/animals/" + animal + "/requests", Map.of("quantity", 1));
        refused(409, seller, "POST", "/requests/" + first + "/sold", Map.of("amount", 1));

        // Both may come and look at it
        step(seller, first, "accept", null);
        step(seller, second, "accept", null);
        refused(404, buyer, "POST", "/requests/" + first + "/sold", Map.of("amount", 1));
        step(seller, first, "sold", Map.of("amount", 82000));

        JsonNode end = detail(buyer, first);
        assertThat(end.at("/request/status").asText()).isEqualTo("SOLD");
        assertThat(end.at("/request/finalAmount").asInt()).isEqualTo(82000);
        assertThat(end.at("/steps").findValuesAsText("type")).containsExactly("REQUESTED", "ACCEPTED", "SOLD");
        assertThat(status(other, second)).isEqualTo("CANCELLED");
        assertThat(notices(other)).contains("TAKEN");
        assertThat(find(buyer, "")).isEmpty();
        assertThat(ok(seller, "GET", "/animals/mine?status=CLOSED", null).at("/items")).hasSize(1);
        refused(409, seller, "POST", "/animals/" + animal + "/renew", null);
    }

    @Test
    void bothRateEachOtherAfterTheSale() throws Exception {
        String animal = sell(buffalo());
        String request = ask(buyer, animal, Map.of("quantity", 1));
        step(seller, request, "accept", null);
        String rating = "/requests/" + request + "/rating";
        refused(409, buyer, "POST", rating, Map.of("stars", 5));
        step(seller, request, "sold", Map.of("amount", 82000));
        refused(404, other, "POST", rating, Map.of("stars", 5));
        refused(400, buyer, "POST", rating, Map.of("stars", 6));
        assertThat(detail(buyer, request).at("/rated").asBoolean()).isFalse();
        assertThat(detail(buyer, request).at("/personRatings/average").isNull()).isTrue();

        step(buyer, request, "rating", Map.of("stars", 4, "comment", "Gives the milk as written"));
        refused(409, buyer, "POST", rating, Map.of("stars", 5));
        JsonNode ofBuyer = detail(buyer, request);
        assertThat(ofBuyer.at("/rated").asBoolean()).isTrue();
        assertThat(ofBuyer.at("/personRatings/average").asDouble()).isEqualTo(4);
        assertThat(ofBuyer.at("/steps").findValuesAsText("type")).containsExactly("REQUESTED", "ACCEPTED", "SOLD");
        assertThat(detail(seller, request).at("/rated").asBoolean()).isFalse();
        assertThat(detail(seller, request).at("/personRatings/count").asInt()).isZero();
        step(seller, request, "rating", Map.of("stars", 5));
        assertThat(notices(seller)).contains("RATED");
        assertThat(notices(buyer)).contains("RATED");

        // Others see it with the next animal
        JsonNode next = ok(other, "GET", "/animals/" + sell(buffalo()), null).at("/ownerRatings");
        assertThat(next.at("/count").asInt()).isEqualTo(1);
        assertThat(next.at("/reviews/0/comment").asText()).isEqualTo("Gives the milk as written");
        assertThat(next.at("/reviews/0/name").asText()).isEqualTo("Buyer");
    }

    @Test
    void aFarmerAddsABoughtAnimalToTheInvestments() throws Exception {
        String request = ask(other, sell(buffalo()), Map.of("quantity", 1));
        step(seller, request, "accept", null);
        String invest = "/api/investments?amount=82000";
        Map<String, Object> cost = Map.of("cycleId", sownCrop(other), "livestockRequestId", request,
                "date", TODAY.toString(), "paid", true);
        refused(409, other, "POST", invest, cost);
        step(seller, request, "sold", Map.of("amount", 82000));
        refused(409, seller, "POST", invest, with(cost, "cycleId", sownCrop(seller)));
        ok(other, "POST", invest, cost);
        refused(409, other, "POST", invest, cost);
        JsonNode added = ok(other, "GET", "/api/investments/of-livestock/" + request, null);
        assertThat(added).hasSize(1);
        assertThat(added.at("/0/livestockRequestId").asText()).isEqualTo(request);
        assertThat(ok(seller, "GET", "/api/investments/of-livestock/" + request, null)).isEmpty();

        // After removing it, it can be split over two crops
        ok(other, "DELETE", "/api/investments/" + added.at("/0/investmentId").asText(), null);
        List<Map<String, Object>> shares = List.of(Map.of("cycleId", sownCrop(other), "amount", 50000),
                Map.of("cycleId", sownCrop(other), "amount", 32000));
        ok(other, "POST", "/api/investments/split", Map.of("livestockRequestId", request, "date", TODAY.toString(),
                "paid", true, "shares", shares));
        assertThat(ok(other, "GET", "/api/investments/of-livestock/" + request, null)).hasSize(2);
    }

    private UUID sownCrop(UUID farmer) {
        Farmer owner = farmerRepository.findByUser_UserId(farmer).orElseGet(() -> {
            Farmer profile = new Farmer();
            profile.setUser(userRepository.findByUserId(farmer).orElseThrow());
            return farmerRepository.saveAndFlush(profile);
        });
        Parcel parcel = new Parcel();
        parcel.setFarmer(owner);
        db.persist(parcel);
        ParcelCropCycle cycle = new ParcelCropCycle();
        cycle.setParcel(parcel);
        cycle.setCrop(db.createQuery("from CropMetaData", CropMetaData.class).setMaxResults(1).getSingleResult());
        cycle.setYear(FinancialYear.of(TODAY).startYear());
        cycle.setSeason(Season.KHARIF);
        db.persist(cycle);
        return cycle.getCycleId();
    }

    @Test
    void partOfAGroupCanBeSold() throws Exception {
        String hens = sell(hens());
        refused(409, buyer, "POST", "/animals/" + hens + "/requests", Map.of("quantity", 21));
        String five = ask(buyer, hens, Map.of("quantity", 5));
        String all = ask(other, hens, Map.of("quantity", 20));
        assertThat(detail(buyer, five).at("/request/amount").asInt()).isEqualTo(2000);
        step(seller, five, "accept", null);
        step(seller, five, "sold", Map.of("amount", 1900));
        assertThat(find(buyer, "").at("/0/quantity").asInt()).isEqualTo(15);
        assertThat(status(other, all)).isEqualTo("DECLINED");
    }

    @Test
    void aPairIsOnlySoldTogether() throws Exception {
        String pair = sell(with(with(with(buffalo(), "quantity", 2), "priceFor", "ALL"), "negotiable", false));
        String request = ask(buyer, pair, Map.of("quantity", 1, "amount", 5));
        assertThat(detail(buyer, request).at("/request/quantity").asInt()).isEqualTo(2);
        assertThat(detail(buyer, request).at("/request/amount").asInt()).isEqualTo(85000); // not negotiable
    }

    @Test
    void sellingItElsewhereTellsWhoWaits() throws Exception {
        String animal = sell(buffalo());
        String request = ask(buyer, animal, Map.of("quantity", 1));
        ok(seller, "POST", "/animals/" + animal + "/status", Map.of("status", "CLOSED"));
        assertThat(status(buyer, request)).isEqualTo("DECLINED");
        assertThat(notices(buyer)).containsExactly("TAKEN");
        // Still seen by who had a request
        ok(buyer, "GET", "/animals/" + animal, null);
        refused(404, other, "GET", "/animals/" + animal, null);
    }

    // Wanted -----------------------------------------------------------------------------------

    @Test
    void whoWantsSuchAnAnimalIsTold() throws Exception {
        ok(buyer, "POST", "/wanted", wantsBuffalo());
        ok(other, "POST", "/wanted", with(wantsBuffalo(), "maxPrice", 50000));
        sell(with(buffalo(), "milkLitres", 8));
        assertThat(notices(buyer)).isEmpty();
        String animal = sell(buffalo());
        JsonNode told = ok(buyer, "GET", "/notices", null).at("/items");
        assertThat(told.findValuesAsText("type")).containsExactly("MATCH");
        assertThat(told.at("/0/animalId").asText()).isEqualTo(animal);
        assertThat(told.at("/0/side").asText()).isEqualTo("BUYER");
        assertThat(notices(other)).isEmpty();
        assertThat(ok(buyer, "GET", "/notices/new?since=2020-01-01T00:00:00", null).at("/count").asInt()).isEqualTo(1);
        ok(buyer, "POST", "/notices/read", null);
        assertThat(ok(buyer, "GET", "/summary", null).at("/unread").asInt()).isZero();
    }

    @Test
    void aSellerAnswersWhoWantsAnAnimal() throws Exception {
        String wanted = ok(buyer, "POST", "/wanted", wantsBuffalo()).asText();
        JsonNode found = ok(seller, "GET", "/wanted?kind=BUFFALO&pincode=" + GIDDALUR, null).at("/items");
        assertThat(found.findValuesAsText("id")).contains(wanted);
        assertThat(found.toString()).doesNotContain("0000000032", KOMAROLU);
        assertThat(ok(seller, "GET", "/wanted/" + wanted + "?pincode=" + GIDDALUR, null).at("/distanceKm").asInt())
                .isBetween(10, 35);

        String animal = sell(buffalo());
        String hens = sell(hens());
        refused(409, seller, "POST", "/wanted/" + wanted + "/offers", Map.of("animalId", hens));
        refused(404, other, "POST", "/wanted/" + wanted + "/offers", Map.of("animalId", animal));
        String offer = ok(seller, "POST", "/wanted/" + wanted + "/offers", Map.of("animalId", animal)).asText();
        refused(409, seller, "POST", "/wanted/" + wanted + "/offers", Map.of("animalId", animal));
        assertThat(detail(buyer, offer).at("/request/toAnswer").asBoolean()).isTrue();
        assertThat(detail(seller, offer).at("/request/toAnswer").asBoolean()).isFalse();
        assertThat(ok(buyer, "GET", "/summary", null).at("/toAnswer").asInt()).isEqualTo(1);

        // Here the buyer answers
        refused(404, seller, "POST", "/requests/" + offer + "/accept", null);
        step(buyer, offer, "accept", null);
        assertThat(detail(buyer, offer).at("/request/phone").asText()).isEqualTo("0000000031");
        assertThat(notices(seller)).containsExactly("ACCEPTED");

        ok(buyer, "POST", "/wanted/" + wanted + "/status", Map.of("status", "CLOSED"));
        refused(404, seller, "GET", "/wanted/" + wanted, null);
        assertThat(ok(buyer, "GET", "/wanted/mine?status=CLOSED", null).at("/items")).hasSize(1);
    }

    // Time -------------------------------------------------------------------------------------

    @Test
    void listingsEndUnlessTheyAreRenewed() throws Exception {
        String animal = sell(buffalo());
        sql("UPDATE livestock_animals SET expires_on = CURRENT_DATE + 2 WHERE id = :id", animal);
        endService.checkAnimal(UUID.fromString(animal));
        db.flush();
        endService.checkAnimal(UUID.fromString(animal));
        assertThat(notices(seller)).containsExactly("ENDING");

        sql("UPDATE livestock_animals SET expires_on = CURRENT_DATE - 2 WHERE id = :id", animal);
        // Also before the job has run
        assertThat(find(buyer, "")).isEmpty();
        refused(409, seller, "POST", "/animals/" + animal + "/status", Map.of("status", "ACTIVE"));
        endService.checkAnimal(UUID.fromString(animal));
        assertThat(notices(seller)).contains("ENDED");

        ok(seller, "POST", "/animals/" + animal + "/renew", null);
        assertThat(find(buyer, "").at("/0/expiresOn").asText()).isEqualTo(TODAY.plusDays(30).toString());

        String wanted = ok(buyer, "POST", "/wanted", wantsBuffalo()).asText();
        sql("UPDATE livestock_wanted SET expires_on = CURRENT_DATE - 2 WHERE id = :id", wanted);
        endService.checkWanted(UUID.fromString(wanted));
        assertThat(ok(buyer, "GET", "/wanted/mine?status=EXPIRED", null).at("/items")).hasSize(1);
        ok(buyer, "POST", "/wanted/" + wanted + "/renew", null);
    }

    @Test
    void requestsWithoutAnAnswerAreClosed() throws Exception {
        String request = ask(buyer, sell(buffalo()), Map.of("quantity", 1));
        requestService.expire(UUID.fromString(request));
        assertThat(status(buyer, request)).isEqualTo("REQUESTED");
        sql("UPDATE livestock_requests SET answer_by = now() - interval '2 days' WHERE id = :id", request);
        refused(409, seller, "POST", "/requests/" + request + "/accept", null);
        job.run();
        assertThat(status(buyer, request)).isEqualTo("EXPIRED");
        assertThat(notices(buyer)).containsExactly("EXPIRED");
    }

    @Test
    void closedAccountsAreGone() throws Exception {
        String request = ask(buyer, sell(buffalo()), Map.of("quantity", 1));
        sql("UPDATE users SET is_active = false WHERE user_id = :id", seller.toString());
        assertThat(find(other, "")).isEmpty();
        job.run();
        assertThat(status(buyer, request)).isEqualTo("CANCELLED");
    }

    // Admin ------------------------------------------------------------------------------------

    @Test
    void anAdminRemovesWhatWasReported() throws Exception {
        String animal = sell(buffalo());
        String request = ask(buyer, animal, Map.of("quantity", 1));
        ok(other, "POST", "/animals/" + animal + "/report", Map.of("reason", "STOLEN", "note", "It is mine"));
        refused(409, other, "POST", "/animals/" + animal + "/report", Map.of("reason", "FAKE"));
        refused(409, seller, "POST", "/animals/" + animal + "/report", Map.of("reason", "FAKE"));
        refused(403, buyer, "GET", "/admin/animals", null);
        JsonNode reported = ok(admin, "GET", "/admin/animals", null).at("/items");
        assertThat(reported.toString()).contains(animal, "It is mine", "0000000031");

        String decision = "/admin/animals/" + animal + "/decision";
        refused(409, admin, "POST", decision, Map.of("decision", "REMOVE"));
        ok(admin, "POST", decision, Map.of("decision", "REMOVE", "note", "Not yours"));
        assertThat(status(buyer, request)).isEqualTo("DECLINED");
        assertThat(ok(seller, "GET", "/animals/" + animal, null).at("/statusNote").asText()).isEqualTo("Not yours");
        refused(409, seller, "POST", "/animals/" + animal + "/renew", null);
        ok(admin, "POST", decision, Map.of("decision", "RESTORE"));
        assertThat(find(buyer, "")).hasSize(1);
        assertThat(notices(seller)).contains("REMOVED", "RESTORED");

        String wanted = ok(buyer, "POST", "/wanted", wantsBuffalo()).asText();
        ok(other, "POST", "/wanted/" + wanted + "/report", Map.of("reason", "FORBIDDEN"));
        assertThat(ok(admin, "GET", "/admin/wanted", null).at("/items").toString()).contains(wanted);
        ok(admin, "POST", "/admin/wanted/" + wanted + "/decision", Map.of("decision", "REMOVE", "note", "No"));
        refused(404, seller, "GET", "/wanted/" + wanted, null);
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
        var request = request(HttpMethod.valueOf(method), path.startsWith("/api/") ? path : "/api/livestock" + path)
                .header("Authorization", "Bearer " + jwtUtil.generateToken(as.toString(),
                        Set.of(as.equals(admin) ? "ADMIN" : as.equals(buyer) ? "BUYER" : "FARMER"), 5))
                .contentType(MediaType.APPLICATION_JSON);
        if (body != null) request.content(json.writeValueAsString(body));
        MockHttpServletResponse response = mockMvc.perform(request).andReturn().getResponse();
        db.flush();
        db.clear();
        return response;
    }
}
