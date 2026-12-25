package com.farmabook.farmAbook.mandi.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Saves rows of the feed. The same rows can be saved again; corrected prices replace the old ones. */
@Slf4j
@Service
public class PriceImportService {

    private static final int BATCH = 500;

    private final JdbcTemplate jdbc;

    public PriceImportService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private record MarketKey(UUID stateId, String district, String market) {
    }

    /** Returns how many rows were saved. Rows of unknown states are left out. */
    @Transactional
    public int save(List<FeedPrice> rows) {
        Map<String, UUID> states = new HashMap<>();
        jdbc.query("SELECT id, name_en FROM states", rs -> {
            states.put(PlaceMatcher.normalize(rs.getString(2)), rs.getObject(1, UUID.class));
        });
        Map<String, UUID> commodities = commodityIds(rows);
        Map<MarketKey, UUID> markets = marketIds();
        Map<UUID, Map<String, UUID>> districts = new HashMap<>();
        Set<String> unknownStates = new HashSet<>();
        List<Object[]> prices = new ArrayList<>();
        for (FeedPrice row : rows) {
            UUID stateId = PlaceMatcher.findState(row.state(), states).orElse(null);
            if (stateId == null) {
                unknownStates.add(row.state());
                continue;
            }
            UUID marketId = markets.computeIfAbsent(new MarketKey(stateId, row.district(), row.market()),
                    key -> addMarket(key, districts.computeIfAbsent(stateId, this::districtIds)));
            prices.add(new Object[]{commodities.get(row.commodity()), marketId, row.variety(), row.grade(),
                    row.date(), row.low(), row.high(), row.modal()});
        }
        jdbc.batchUpdate("""
                INSERT INTO mandi_prices (id, commodity_id, market_id, variety, grade, price_date,
                                          min_price, max_price, modal_price)
                VALUES (gen_random_uuid(), ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (commodity_id, market_id, variety, grade, price_date) DO UPDATE
                SET min_price = excluded.min_price, max_price = excluded.max_price, modal_price = excluded.modal_price
                """, prices, BATCH, (statement, price) -> {
            for (int i = 0; i < price.length; i++) {
                statement.setObject(i + 1, price[i]);
            }
        });
        if (!unknownStates.isEmpty()) {
            log.warn("Mandi prices of unknown states were left out: {}", unknownStates);
        }
        return prices.size();
    }

    /** Adds new names. They get the crop with exactly the same name, if there is one. */
    private Map<String, UUID> commodityIds(List<FeedPrice> rows) {
        List<Object[]> names = rows.stream().map(FeedPrice::commodity).distinct().sorted()
                .map(name -> new Object[]{name, name}).toList();
        jdbc.batchUpdate("""
                INSERT INTO mandi_commodities (id, name, crop_id)
                VALUES (gen_random_uuid(), ?,
                        (SELECT id FROM crops WHERE lower(crop_name) = lower(?) ORDER BY crop_code LIMIT 1))
                ON CONFLICT (name) DO NOTHING""", names);
        Map<String, UUID> ids = new HashMap<>();
        jdbc.query("SELECT id, name FROM mandi_commodities", rs -> {
            ids.put(rs.getString(2), rs.getObject(1, UUID.class));
        });
        return ids;
    }

    private Map<MarketKey, UUID> marketIds() {
        Map<MarketKey, UUID> ids = new HashMap<>();
        jdbc.query("SELECT id, state_id, district_name, name FROM mandi_markets", rs -> {
            ids.put(new MarketKey(rs.getObject(2, UUID.class), rs.getString(3), rs.getString(4)),
                    rs.getObject(1, UUID.class));
        });
        return ids;
    }

    private Map<String, UUID> districtIds(UUID stateId) {
        Map<String, UUID> ids = new HashMap<>();
        jdbc.query("SELECT id, name_en FROM districts WHERE state_id = ?", rs -> {
            ids.put(PlaceMatcher.normalize(rs.getString(2)), rs.getObject(1, UUID.class));
        }, stateId);
        return ids;
    }

    private UUID addMarket(MarketKey key, Map<String, UUID> districts) {
        return jdbc.queryForObject("""
                INSERT INTO mandi_markets (id, state_id, district_id, district_name, name)
                VALUES (gen_random_uuid(), ?, ?, ?, ?)
                ON CONFLICT (state_id, district_name, name) DO UPDATE SET name = excluded.name
                RETURNING id""", UUID.class, key.stateId(),
                PlaceMatcher.findDistrict(key.district(), districts).orElse(null), key.district(), key.market());
    }
}
