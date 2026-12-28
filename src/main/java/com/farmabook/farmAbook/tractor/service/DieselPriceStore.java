package com.farmabook.farmAbook.tractor.service;

import com.farmabook.farmAbook.catalog.location.service.PlaceMatcher;
import com.farmabook.farmAbook.tractor.dto.DieselPriceDTO;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** The latest diesel price of each state and district. */
@Service
public class DieselPriceStore {

    /** Older prices are not shown as the price of the area any more. */
    private static final int MAX_AGE_DAYS = 30;

    private final JdbcTemplate jdbc;

    public DieselPriceStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private record Place(UUID stateId, UUID districtId) {
    }

    /** Answers with the number of saved prices. */
    @Transactional
    public int save(DieselFeedClient.Feed feed) {
        Map<String, UUID> states = new HashMap<>();
        jdbc.query("SELECT id, name_en FROM states", rs -> {
            states.put(PlaceMatcher.normalize(rs.getString(2)), rs.getObject(1, UUID.class));
        });
        Map<UUID, Map<String, UUID>> districts = new HashMap<>();
        jdbc.query("SELECT state_id, id, name_en FROM districts", rs -> {
            districts.computeIfAbsent(rs.getObject(1, UUID.class), id -> new HashMap<>())
                    .put(PlaceMatcher.normalize(rs.getString(3)), rs.getObject(2, UUID.class));
        });
        Set<Place> saved = new HashSet<>();
        // Names written like ours first: the feed also has other spellings of the same place
        List<DieselFeedClient.FeedPrice> exactFirst = feed.prices().stream()
                .sorted(Comparator.comparing(row -> !isOurName(row, states, districts))).toList();
        for (DieselFeedClient.FeedPrice row : exactFirst) {
            UUID state = PlaceMatcher.findState(row.state(), states).orElse(null);
            if (state == null) continue;
            boolean wholeState = PlaceMatcher.normalize(row.state()).equals(PlaceMatcher.normalize(row.district()));
            Map<String, UUID> ofState = districts.getOrDefault(state, Map.of());
            if (wholeState) put(new Place(state, null), row, feed.date(), saved);
            PlaceMatcher.findDistrict(row.district(), ofState)
                    .ifPresent(district -> put(new Place(state, district), row, feed.date(), saved));
        }
        return saved.size();
    }

    private static boolean isOurName(DieselFeedClient.FeedPrice row, Map<String, UUID> states,
                                     Map<UUID, Map<String, UUID>> districts) {
        return PlaceMatcher.findState(row.state(), states)
                .map(state -> districts.getOrDefault(state, Map.of()).containsKey(PlaceMatcher.normalize(row.district())))
                .orElse(false);
    }

    private void put(Place place, DieselFeedClient.FeedPrice row, LocalDate date, Set<Place> saved) {
        if (!saved.add(place)) return;
        jdbc.update("""
                INSERT INTO diesel_prices (state_id, district_id, price, price_date) VALUES (?, ?, ?, ?)
                ON CONFLICT (state_id, district_id) DO UPDATE SET price = excluded.price, price_date = excluded.price_date
                """, place.stateId(), place.districtId(), row.price(), date);
    }

    /** Price in the district of the farmer, or in their state. Empty when it is unknown or too old. */
    public Optional<DieselPriceDTO> find(Long farmerId) {
        return jdbc.query("""
                SELECT p.price, coalesce(d.name_en, s.name_en), p.price_date
                FROM farmer f
                JOIN diesel_prices p ON p.state_id = f.state_id
                    AND (p.district_id = f.district_id OR p.district_id IS NULL)
                JOIN states s ON s.id = p.state_id
                LEFT JOIN districts d ON d.id = p.district_id
                WHERE f.id = ? AND p.price_date >= ?
                ORDER BY p.district_id IS NULL
                LIMIT 1""",
                (rs, i) -> new DieselPriceDTO(rs.getBigDecimal(1), DieselPriceDTO.Source.AREA, rs.getString(2),
                        rs.getObject(3, LocalDate.class)),
                farmerId, LocalDate.now().minusDays(MAX_AGE_DAYS)).stream().findFirst();
    }
}
