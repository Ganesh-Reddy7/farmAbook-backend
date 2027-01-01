package com.farmabook.farmAbook.weather;

import com.farmabook.farmAbook.booking.entity.ServiceBooking;
import com.farmabook.farmAbook.booking.entity.ServiceOffering;
import com.farmabook.farmAbook.booking.entity.ServiceProvider;
import com.farmabook.farmAbook.booking.entity.ServiceType;
import com.farmabook.farmAbook.booking.entity.ServiceWork;
import com.farmabook.farmAbook.booking.enums.BookingStatus;
import com.farmabook.farmAbook.booking.enums.OfferingStatus;
import com.farmabook.farmAbook.catalog.location.entity.Pincode;
import com.farmabook.farmAbook.catalog.location.entity.SubDistrict;
import com.farmabook.farmAbook.common.security.JwtUtil;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.weather.service.BookingWeatherJob;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Weather over HTTP, with a stand-in for open-meteo.com that moves a real answer to the present day.
 * Needs Postgres with the files in db/ up to 2027-01-23-booking-weather.sql applied. Everything is rolled back.
 */
@SpringBootTest(properties = {"mandi.feed.api-key=", "diesel.feed.url=", "news.feed.enabled=false"})
@AutoConfigureMockMvc
@Transactional
class WeatherFlowTest {

    private static final List<URI> ASKED = new CopyOnWriteArrayList<>();
    private static HttpServer server;

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper json;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private EntityManager db;
    @Autowired private BookingWeatherJob weatherJob;

    private UUID user;
    private Long farmer;

    @DynamicPropertySource
    static void feed(DynamicPropertyRegistry registry) throws Exception {
        String recorded = new String(WeatherFlowTest.class.getResourceAsStream("/weather/open-meteo.json").readAllBytes());
        long moved = ChronoUnit.DAYS.between(LocalDate.of(2026, 12, 29), LocalDate.now());
        String answer = Pattern.compile("20\\d\\d-\\d\\d-\\d\\d").matcher(recorded)
                .replaceAll(m -> LocalDate.parse(m.group()).plusDays(moved).toString());
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", call -> {
            ASKED.add(call.getRequestURI());
            byte[] body = answer.getBytes();
            call.getResponseHeaders().add("Content-Type", "application/json");
            call.sendResponseHeaders(200, body.length);
            call.getResponseBody().write(body);
            call.close();
        });
        server.start();
        registry.add("weather.feed.url", () -> "http://127.0.0.1:" + server.getAddress().getPort() + "/forecast");
    }

    @AfterAll
    static void stop() {
        server.stop(0);
    }

    @BeforeEach
    void setUp() {
        User u = new User();
        u.setUsername("Anil");
        u.setPhone("0000000001");
        u.setEmail("anil@weather.test");
        u.setPassword("-");
        db.persist(u);
        Farmer f = new Farmer();
        f.setUser(u);
        f.setName("Anil");
        db.persist(f);
        user = u.getUserId();
        farmer = f.getId();
    }

    private SubDistrict mandal(String name, String district) {
        return db.createQuery("from SubDistrict where nameEn = :n and district.nameEn = :d", SubDistrict.class)
                .setParameter("n", name).setParameter("d", district).getSingleResult();
    }

    private void livesIn(SubDistrict mandal) {
        Farmer f = db.find(Farmer.class, farmer);
        f.setSubDistrict(mandal);
        f.setDistrict(mandal.getDistrict());
        f.setState(mandal.getDistrict().getState());
    }

    private MockHttpServletResponse send(String place) throws Exception {
        db.flush();
        db.clear();
        return mockMvc.perform(get("/api/weather" + (place == null ? "" : "?" + place))
                .header("Authorization", "Bearer " + jwtUtil.generateToken(user.toString(), Set.of("FARMER"), 5)))
                .andReturn().getResponse();
    }

    private JsonNode weather(String place) throws Exception {
        var response = send(place);
        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
        return json.readTree(response.getContentAsString()).at("/response");
    }

    @Test
    void asksForAPlaceWhenNoneIsKnown() throws Exception {
        assertThat(send(null).getStatus()).isEqualTo(409);
        SubDistrict other = mandal("Baramati", "Pune");
        JsonNode weather = weather("subDistrictId=" + other.getId());
        assertThat(weather.at("/place/name").asText()).isEqualTo("Baramati");
        assertThat(weather.at("/place/kind").asText()).isEqualTo("OTHER");
        assertThat(weather.at("/places")).isEmpty();
        assertThat(weather("districtId=" + other.getDistrict().getId()).at("/place/name").asText()).isEqualTo("Pune");
        assertThat(send("subDistrictId=" + UUID.randomUUID()).getStatus()).isEqualTo(409);
    }

    @Test
    void showsTheWeatherAtHomeWithAdviceAndPlans() throws Exception {
        livesIn(mandal("Racherla", "Markapuram"));
        LocalDateTime tomorrow = LocalDate.now().plusDays(1).atTime(9, 0);
        db.createNativeQuery("""
                INSERT INTO tractor_schedule (farmer_id, job_type, client_display_name, status, schedule_datetime, area,
                    area_in_acres, area_unit, worked_seconds) VALUES (?, 'Ploughing', 'Ramesh', 'PENDING', ?, 1, 1, 'ACRE', 0)""")
                .setParameter(1, farmer).setParameter(2, tomorrow).executeUpdate();
        ASKED.clear();
        JsonNode weather = weather(null);
        assertThat(weather.at("/place/name").asText()).isEqualTo("Racherla");
        assertThat(weather.at("/place/kind").asText()).isEqualTo("HOME");
        assertThat(weather.at("/hours")).hasSize(48);
        assertThat(weather.at("/days")).hasSize(10);
        assertThat(weather.at("/days/0/date").asText()).isEqualTo(LocalDate.now().toString());
        assertThat(weather.at("/pastDays")).hasSize(7);
        assertThat(weather.at("/works")).hasSize(9);
        assertThat(weather.at("/water/state").asText()).isEqualTo("DRY");
        assertThat(weather.at("/plans")).hasSize(1);
        assertThat(weather.at("/plans/0/client").asText()).isEqualTo("Ramesh");
        assertThat(weather.at("/plans/0/rainOn").isNull()).isTrue();

        // Only a rounded position leaves the backend
        assertThat(ASKED).hasSize(1);
        assertThat(ASKED.get(0).getQuery()).contains("latitude=15.5&longitude=79.0&")
                .doesNotContain(user.toString()).doesNotContain("Racherla");
        weather(null);
        assertThat(ASKED).as("kept for an hour").hasSize(1);
    }

    @Test
    void phonesAskForHeavyRainWithoutALogin() throws Exception {
        SubDistrict home = mandal("Baramati", "Pune");
        db.createNativeQuery("UPDATE farmer SET sub_district_id = NULL WHERE sub_district_id = ?")
                .setParameter(1, home.getId()).executeUpdate();
        String path = "/api/weather/heavy-rain?subDistrictId=" + home.getId();
        ASKED.clear();
        assertThat(mockMvc.perform(get(path)).andReturn().getResponse().getStatus()).isEqualTo(200);
        assertThat(ASKED).as("nobody lives there").isEmpty();
        livesIn(home);
        db.flush();
        var response = mockMvc.perform(get(path)).andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(json.readTree(response.getContentAsString()).at("/response").isNull()).as("a dry week").isTrue();
        assertThat(mockMvc.perform(get("/api/weather")).andReturn().getResponse().getStatus()).isEqualTo(403);
    }

    private MockHttpServletResponse work(String work, String times) throws Exception {
        return mockMvc.perform(get("/api/weather/work").param("work", work).param("pincode", "523357")
                .param("times", times)
                .header("Authorization", "Bearer " + jwtUtil.generateToken(user.toString(), Set.of("SERVICE_PROVIDER"), 5)))
                .andReturn().getResponse();
    }

    @Test
    void tellsWhenTheWeatherDisturbsBookedWork() throws Exception {
        ASKED.clear();
        var response = work("HARVESTER_PADDY", "00:00-03:00,12:00-15:00");
        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
        JsonNode weather = json.readTree(response.getContentAsString()).at("/response");
        assertThat(weather.at("/rule").asText()).isEqualTo("HARVEST");
        assertThat(weather.at("/until").asText()).isEqualTo(LocalDate.now().plusDays(9).toString());
        assertThat(weather.at("/risks")).isNotEmpty()
                .filteredOn(r -> r.at("/start").asText().equals("00:00:00")).as("damp at night")
                .isNotEmpty().allMatch(r -> r.at("/kind").asText().equals("HUMID"));
        assertThat(weather.at("/risks")).filteredOn(r -> r.at("/start").asText().equals("12:00:00"))
                .as("dry at noon, but for one day with rain").singleElement().satisfies(r -> {
                    assertThat(r.at("/kind").asText()).isEqualTo("RAIN");
                    assertThat(r.at("/from").asText()).endsWith("T13:00:00");
                });
        // The PIN code never leaves the backend, only the rounded position
        assertThat(ASKED).allSatisfy(uri -> assertThat(uri.getQuery()).doesNotContain("523357"));

        assertThat(work("HARVESTER_PADDY", "noon").getStatus()).isEqualTo(409);
        assertThat(work("NO_SUCH_WORK", "08:00-10:00").getStatus()).isEqualTo(404);
        assertThat(db.createNativeQuery("SELECT code FROM service_works WHERE weather_rule IS NULL").getResultList())
                .as("every work has a rule").isEmpty();
        assertThat(mockMvc.perform(get("/api/weather/work")).andReturn().getResponse().getStatus()).isEqualTo(403);
    }

    /** Harvesting from 12 to 15 h. The forecast has rain for tomorrow and a dry day after it. */
    private ServiceBooking harvest(UUID provider, BookingStatus status, int daysAhead, boolean longAgo) {
        ServiceOffering offering = db.createQuery("from ServiceOffering where provider.userId = :p", ServiceOffering.class)
                .setParameter("p", provider).getSingleResult();
        ServiceBooking b = new ServiceBooking();
        b.setBookingNo(-db.createQuery("select count(b) from ServiceBooking b", Long.class).getSingleResult() - 1);
        b.setOffering(offering);
        b.setWork(db.find(ServiceWork.class, "HARVESTER_PADDY"));
        b.setFarmerId(user);
        b.setFarmerName("Anil");
        b.setFarmerPhone("0000000001");
        b.setDay(LocalDate.now().plusDays(daysAhead));
        b.setStartTime(LocalTime.of(12, 0));
        b.setEndTime(LocalTime.of(15, 0));
        b.setPincode(db.find(Pincode.class, "523357"));
        b.setPlace("Near the temple");
        b.setPrice(BigDecimal.TEN);
        b.setQuantity(BigDecimal.ONE);
        b.setAmount(BigDecimal.TEN);
        b.setStatus(status);
        b.setAnswerBy(LocalDateTime.now().plusDays(1));
        db.persist(b);
        db.flush();
        if (longAgo) bookedLongAgo(b);
        return b;
    }

    private void bookedLongAgo(ServiceBooking booking) {
        db.createNativeQuery("UPDATE service_bookings SET updated_at = now() - interval '1 day' WHERE id = ?")
                .setParameter(1, booking.getId()).executeUpdate();
        db.clear();
    }

    private UUID provider() {
        User u = new User();
        u.setUsername("Ravi");
        u.setPhone("0000000002");
        u.setEmail("ravi@weather.test");
        u.setPassword("-");
        db.persist(u);
        ServiceProvider p = new ServiceProvider();
        p.setUserId(u.getUserId());
        p.setName("Ravi");
        p.setPhone("9000000002");
        p.setBase(db.find(Pincode.class, "523357"));
        p.setRadiusKm((short) 20);
        db.persist(p);
        ServiceOffering o = new ServiceOffering();
        o.setProvider(p);
        o.setType(db.find(ServiceType.class, "HARVESTER"));
        o.setStatus(OfferingStatus.APPROVED);
        o.setLicenceNumber("L-1");
        o.setMachines((short) 1);
        o.setSubmittedAt(LocalDateTime.now());
        db.persist(o);
        return u.getUserId();
    }

    private List<?> told(ServiceBooking booking, UUID recipient) {
        weatherJob.check();
        db.flush();
        db.clear();
        return db.createNativeQuery("""
                SELECT detail FROM service_events WHERE type = 'WEATHER' AND booking_id = ? AND recipient_id = ?
                ORDER BY created_at""").setParameter(1, booking.getId()).setParameter(2, recipient).getResultList();
    }

    @Test
    void tellsBothSidesOnceWhenTheWeatherTurnsBad() throws Exception {
        UUID provider = provider();
        ServiceBooking agreed = harvest(provider, BookingStatus.ACCEPTED, 1, true);
        ServiceBooking dry = harvest(provider, BookingStatus.ACCEPTED, 2, true);
        ServiceBooking open = harvest(provider, BookingStatus.REQUESTED, 1, true);
        assertThat(told(agreed, user)).isEqualTo(List.of("RAIN"));
        assertThat(told(agreed, provider)).as("the second check is silent").isEqualTo(List.of("RAIN"));
        assertThat(told(dry, user)).isEmpty();
        assertThat(told(open, user)).as("nobody agreed yet").isEmpty();

        var response = mockMvc.perform(get("/api/services/notices").header("Authorization",
                "Bearer " + jwtUtil.generateToken(user.toString(), Set.of("FARMER"), 5))).andReturn().getResponse();
        JsonNode notice = json.readTree(response.getContentAsString()).at("/response/items/0");
        assertThat(notice.at("/type").asText()).isEqualTo("WEATHER");
        assertThat(notice.at("/detail").asText()).isEqualTo("RAIN");
        assertThat(notice.at("/bookingId").asText()).isEqualTo(agreed.getId().toString());
        response = mockMvc.perform(get("/api/services/bookings/" + agreed.getId()).header("Authorization",
                "Bearer " + jwtUtil.generateToken(user.toString(), Set.of("FARMER"), 5))).andReturn().getResponse();
        assertThat(json.readTree(response.getContentAsString()).at("/response/steps")).as("no step").isEmpty();
    }

    @Test
    void doesNotRepeatWhatWasSeenWhileBooking() {
        UUID provider = provider();
        ServiceBooking booking = harvest(provider, BookingStatus.ACCEPTED, 1, false);
        assertThat(told(booking, user)).as("just booked").isEmpty();
        bookedLongAgo(booking);
        assertThat(told(booking, user)).as("known since then").isEmpty();

        // It was only hot then, rain is worse
        db.createNativeQuery("UPDATE booking_weather SET worst = 'HEAT' WHERE booking_id = ?")
                .setParameter(1, booking.getId()).executeUpdate();
        assertThat(told(booking, user)).isEqualTo(List.of("RAIN"));

        // Moved long ago from a day with other weather: checked anew
        db.createNativeQuery("UPDATE booking_weather SET day = day - 1 WHERE booking_id = ?")
                .setParameter(1, booking.getId()).executeUpdate();
        assertThat(told(booking, provider)).hasSize(2);
    }
}
