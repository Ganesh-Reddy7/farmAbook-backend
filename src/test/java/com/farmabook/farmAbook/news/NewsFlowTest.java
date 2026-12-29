package com.farmabook.farmAbook.news;

import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;
import com.farmabook.farmAbook.common.security.JwtUtil;
import com.farmabook.farmAbook.common.util.FinancialYear;
import com.farmabook.farmAbook.cultivation.entity.ParcelCropCycle;
import com.farmabook.farmAbook.cultivation.enums.Season;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.land.entity.Parcel;
import com.farmabook.farmAbook.news.service.NewsImportJob;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.GZIPOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * News from feed to answer, with a stand-in for the publishers.
 * Needs Postgres with the files in db/ up to 2027-01-08-news.sql applied. Everything is rolled back.
 */
@SpringBootTest(properties = {"mandi.feed.api-key=", "diesel.feed.url=", "news.feed.enabled=false"})
@AutoConfigureMockMvc
@Transactional
class NewsFlowTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper json;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private EntityManager db;
    @Autowired private NewsImportJob job;

    private final Map<String, String> feeds = new ConcurrentHashMap<>();
    private HttpServer server;
    private User user;

    @BeforeEach
    void setUp() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", call -> {
            String feed = feeds.get(call.getRequestURI().getPath());
            byte[] body = (feed == null ? "" : "<rss><channel>" + feed + "</channel></rss>").getBytes(StandardCharsets.UTF_8);
            if (feed != null && "gzip".equals(call.getRequestHeaders().getFirst("Accept-Encoding"))) {
                var packed = new ByteArrayOutputStream();
                try (var gzip = new GZIPOutputStream(packed)) {
                    gzip.write(body);
                }
                body = packed.toByteArray();
                call.getResponseHeaders().add("Content-Encoding", "gzip");
            }
            call.sendResponseHeaders(feed == null ? 500 : 200, body.length == 0 ? -1 : body.length);
            call.getResponseBody().write(body);
            call.close();
        });
        server.start();
        db.createNativeQuery("DELETE FROM news_sources").executeUpdate();
        user = user("0000000001");
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private User user(String phone) {
        User u = new User();
        u.setUsername("Anil");
        u.setPhone(phone);
        u.setEmail(phone + "@news.test");
        u.setPassword("-");
        db.persist(u);
        return u;
    }

    private void source(String name, String language) {
        db.createNativeQuery("INSERT INTO news_sources (name, url, language) VALUES (?, ?, ?)")
                .setParameter(1, name).setParameter(2, "http://127.0.0.1:" + server.getAddress().getPort() + "/" + name)
                .setParameter(3, language).executeUpdate();
    }

    private static String item(String title, String id, long hoursAgo) {
        return "<item><title>" + title + "</title><link>https://news.test/" + id + "</link><pubDate>"
                + DateTimeFormatter.RFC_1123_DATE_TIME.format(Instant.now().minus(hoursAgo, ChronoUnit.HOURS).atOffset(ZoneOffset.UTC))
                + "</pubDate></item>";
    }

    private void load() {
        job.load();
        db.flush();
        db.clear();
    }

    private MockHttpServletResponse send(HttpMethod method, String path, User as) throws Exception {
        var response = mockMvc.perform(request(method, "/api/news" + path)
                .header("Authorization", "Bearer " + jwtUtil.generateToken(as.getUserId().toString(), Set.of("FARMER"), 5)))
                .andReturn().getResponse();
        db.flush();
        db.clear();
        return response;
    }

    private JsonNode news(String path) throws Exception {
        var response = send(HttpMethod.GET, path, user);
        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
        return json.readTree(response.getContentAsString(StandardCharsets.UTF_8)).at("/response");
    }

    private static List<String> titles(JsonNode items) {
        List<String> titles = new ArrayList<>();
        items.forEach(news -> titles.add(news.at("/title").asText()));
        return titles;
    }

    private void sows(String cropCode) {
        Farmer farmer = new Farmer();
        farmer.setUser(db.getReference(User.class, user.getId()));
        farmer.setName("Anil");
        db.persist(farmer);
        Parcel parcel = new Parcel();
        parcel.setFarmer(farmer);
        db.persist(parcel);
        ParcelCropCycle cycle = new ParcelCropCycle();
        cycle.setParcel(parcel);
        cycle.setCrop(db.createQuery("from CropMetaData where cropName = :n", CropMetaData.class)
                .setParameter("n", cropCode).setMaxResults(1).getSingleResult());
        cycle.setYear(FinancialYear.of(LocalDate.now()).startYear());
        cycle.setSeason(Season.RABI);
        db.persist(cycle);
        db.flush();
        db.clear();
    }

    @Test
    void loadsSortsAndFiltersTheNews() throws Exception {
        source("Down", "en");
        source("First", "en");
        source("Second", "en");
        source("Hindi", "hi");
        feeds.put("/First", item("Onion prices crash as farmers bring their crop", "1", 5)
                + item("Cricket team visits farmers", "2", 1) + item("Dairy farmers ask for relief", "3", 2)
                + item("Farmers of last year", "4", 24 * 40));
        feeds.put("/Second", item("Onion prices crash as farmers bring the crop", "5", 4)
                + item("Farmers from tomorrow", "6", -20));
        feeds.put("/Hindi", item("गेहूं की बुवाई पिछड़ी, किसान चिंतित", "7", 3));
        load();

        JsonNode english = news("?languages=en");
        assertThat(titles(english.at("/items"))).as("newest first, every story once").containsExactly(
                "Farmers from tomorrow", "Dairy farmers ask for relief", "Onion prices crash as farmers bring their crop");
        assertThat(Instant.parse(english.at("/items/0/publishedAt").asText())).isBeforeOrEqualTo(Instant.now());
        assertThat(english.at("/hasMore").asBoolean()).isFalse();
        JsonNode onion = english.at("/items/2");
        assertThat(onion.at("/publisher").asText()).isEqualTo("First");
        assertThat(onion.at("/url").asText()).isEqualTo("https://news.test/1");
        assertThat(onion.at("/crops/0").asText()).isEqualTo("Onion");
        assertThat(news("?languages=en,hi").at("/items")).hasSize(4);
        assertThat(titles(news("?languages=en&topic=PRICES").at("/items")))
                .containsExactly("Onion prices crash as farmers bring their crop");
        assertThat(send(HttpMethod.GET, "?languages=en&topic=GOSSIP", user).getStatus()).isEqualTo(400);

        load();
        assertThat(news("?languages=en").at("/items")).as("nothing twice").hasSize(3);

        db.createNativeQuery("UPDATE news_sources SET enabled = false WHERE name = 'First'").executeUpdate();
        assertThat(titles(news("?languages=en").at("/items"))).containsExactly("Farmers from tomorrow");
    }

    @Test
    void showsNewsAboutTheCropsOfTheFarmerFirst() throws Exception {
        source("First", "en");
        StringBuilder feed = new StringBuilder(item("Wheat farmers get new seed", "w", 30));
        String[] words = {"alpha", "bravo", "charlie", "delta", "echo", "foxtrot", "golf", "hotel", "india", "juliet", "kilo",
                "lima", "mike", "november", "oscar", "papa", "quebec", "romeo", "sierra", "tango", "uniform", "victor"};
        for (int i = 0; i < words.length; i++) {
            feed.append(item("Farmers " + words[i] + " " + words[i] + "x " + words[i] + "y", words[i], i + 1));
        }
        feeds.put("/First", feed.toString());
        load();

        JsonNode before = news("/for-you?languages=en");
        assertThat(before.at("/hasCrops").asBoolean()).isFalse();
        assertThat(before.at("/myCrops/items")).isEmpty();
        assertThat(before.at("/latest")).hasSize(20);
        assertThat(news("?languages=en&myCrops=true").at("/items")).isEmpty();

        sows("Wheat");
        JsonNode after = news("/for-you?languages=en");
        assertThat(after.at("/hasCrops").asBoolean()).isTrue();
        assertThat(titles(after.at("/myCrops/items"))).containsExactly("Wheat farmers get new seed");
        assertThat(titles(after.at("/latest"))).hasSize(20).doesNotContain("Wheat farmers get new seed");
        assertThat(titles(news("?languages=en&myCrops=true").at("/items"))).containsExactly("Wheat farmers get new seed");

        assertThat(news("?languages=en").at("/hasMore").asBoolean()).isTrue();
        JsonNode last = news("?languages=en&page=1");
        assertThat(last.at("/items")).hasSize(3);
        assertThat(last.at("/hasMore").asBoolean()).isFalse();
    }

    @Test
    void notifiesAboutCropsAndSchemesOnce() throws Exception {
        source("First", "en");
        feeds.put("/First", item("Farmers get a new subsidy from the government scheme", "s", 3)
                + item("Wheat farmers sow early", "w", 9) + item("Wheat farmers meet minister today", "late", 0)
                + item("Dairy farmers ask for relief", "d", 4) + item("Wheat farmers wait for rain in old times", "old", 24 * 4));
        load();
        String since = "/alert?languages=en&since=";
        Instant longAgo = Instant.now().minus(20, ChronoUnit.DAYS);

        JsonNode schemes = news(since + longAgo);
        assertThat(schemes.at("/news/url").asText()).as("without crops").isEqualTo("https://news.test/s");
        assertThat(schemes.at("/more").asInt()).isZero();

        sows("Wheat");
        JsonNode mine = news(since + longAgo);
        assertThat(mine.at("/news/url").asText()).as("own crops first").isEqualTo("https://news.test/w");
        assertThat(mine.at("/more").asInt()).as("neither old, nor others, nor the very latest").isEqualTo(1);
        assertThat(news(since + mine.at("/until").asText()).isNull()).as("only once").isTrue();
        assertThat(news("/alert?languages=te&since=" + longAgo).isNull()).isTrue();
        assertThat(send(HttpMethod.GET, since + "yesterday", user).getStatus()).isEqualTo(400);
    }

    @Test
    void keepsWhatSomebodySaved() throws Exception {
        source("First", "en");
        feeds.put("/First", item("Farmers save this", "1", 24 * 29) + item("Dairy news of old days", "2", 24 * 29));
        load();
        String id = news("?languages=en&topic=OTHER").at("/items/0/id").asText();
        assertThat(send(HttpMethod.PUT, "/" + id + "/saved", user).getStatus()).isEqualTo(200);
        assertThat(send(HttpMethod.PUT, "/" + id + "/saved", user).getStatus()).as("again").isEqualTo(200);
        assertThat(send(HttpMethod.PUT, "/" + UUID.randomUUID() + "/saved", user).getStatus()).isEqualTo(404);
        assertThat(news("?languages=en&topic=OTHER").at("/items/0/saved").asBoolean()).isTrue();

        db.createNativeQuery("UPDATE news_articles SET published_at = published_at - interval '10 days'").executeUpdate();
        feeds.put("/First", "");
        load();
        assertThat(titles(news("?languages=en").at("/items"))).containsExactly("Farmers save this");
        assertThat(titles(news("/saved").at("/items"))).containsExactly("Farmers save this");
        User other = user("0000000002");
        assertThat(json.readTree(send(HttpMethod.GET, "/saved", other).getContentAsString()).at("/response/items"))
                .as("only their own").isEmpty();

        assertThat(send(HttpMethod.DELETE, "/" + id + "/saved", user).getStatus()).isEqualTo(200);
        assertThat(news("/saved").at("/items")).isEmpty();
        load();
        assertThat(news("?languages=en").at("/items")).isEmpty();
    }

    @Test
    void needsALogin() throws Exception {
        assertThat(mockMvc.perform(request(HttpMethod.GET, "/api/news?languages=en")).andReturn().getResponse().getStatus())
                .isEqualTo(403);
    }
}
