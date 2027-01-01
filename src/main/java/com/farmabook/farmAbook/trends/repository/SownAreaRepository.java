package com.farmabook.farmAbook.trends.repository;

import com.farmabook.farmAbook.cultivation.enums.Season;
import com.farmabook.farmAbook.trends.enums.AreaLevel;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Adds up what is sown. Our crop list has some crops several times, so crops with the same name count as one and have
 * the first of their ids.
 */
@Repository
public class SownAreaRepository {

    /** @param farmers null for government figures */
    public record SownCrop(UUID cropId, String cropName, BigDecimal acres, Long farmers) {
    }

    /** @param id null for India */
    public record Place(AreaLevel level, UUID id, String name) {
    }

    public record OwnPlaces(UUID villageId, String village, UUID subDistrictId, String subDistrict,
                            UUID districtId, String district, UUID stateId, String state) {
    }

    private final JdbcClient jdbc;

    public SownAreaRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Where the farmer's largest land is, or where the farmer lives. */
    public Optional<OwnPlaces> findOwnPlaces(UUID userId) {
        return jdbc.sql("""
                SELECT v.id AS village_id, v.name_en AS village, m.id AS sub_district_id, m.name_en AS sub_district,
                       d.id AS district_id, d.name_en AS district, s.id AS state_id, s.name_en AS state
                FROM (SELECT p.village_id, p.sub_district_id, p.district_id, p.state_id, 0 AS sort, p.area_in_acres
                      FROM parcels p JOIN farmer f ON f.farmer_id = p.farmer_id
                      WHERE f.user_id = :user AND p.is_active AND p.state_id IS NOT NULL
                      UNION ALL
                      SELECT village_id, sub_district_id, district_id, state_id, 1, NULL
                      FROM farmer WHERE user_id = :user AND state_id IS NOT NULL) own
                JOIN states s ON s.id = own.state_id
                LEFT JOIN districts d ON d.id = own.district_id
                LEFT JOIN sub_districts m ON m.id = own.sub_district_id
                LEFT JOIN villages v ON v.id = own.village_id
                ORDER BY own.sort, own.area_in_acres DESC NULLS LAST
                LIMIT 1""")
                .param("user", userId).query(OwnPlaces.class).optional();
    }

    /** How many farmers recorded a crop there. */
    public long countFarmers(Place place, int year, Season season) {
        return jdbc.sql("SELECT count(DISTINCT p.farmer_id)" + recorded(place))
                .param("place", place.id()).param("year", year).param("season", name(season))
                .query(Long.class).single();
    }

    /** What farmers recorded, the most acres first, only crops of so many farmers or more. */
    public List<SownCrop> findRecorded(Place place, int year, Season season, int minFarmers) {
        return jdbc.sql("""
                SELECT (SELECT k.id FROM crops k WHERE k.crop_name = c.crop_name ORDER BY k.id LIMIT 1) AS crop_id,
                       c.crop_name, sum(y.area) AS acres, count(DISTINCT p.farmer_id) AS farmers"""
                + recorded(place) + """
                 GROUP BY c.crop_name
                HAVING count(DISTINCT p.farmer_id) >= :minFarmers
                ORDER BY acres DESC, c.crop_name""")
                .param("place", place.id()).param("year", year).param("season", name(season))
                .param("minFarmers", minFarmers)
                .query(SownCrop.class).list();
    }

    public Optional<Integer> findGovernmentYear() {
        return jdbc.sql("SELECT max(year) FROM government_crop_areas").query(Integer.class).optional();
    }

    /** Official figures of a district, a state or India, the most acres first. */
    public List<SownCrop> findGovernment(Place place, int year, Season season) {
        String where = switch (place.level()) {
            case DISTRICT -> "d.id = CAST(:place AS uuid)";
            case STATE -> "d.state_id = CAST(:place AS uuid)";
            case INDIA -> "CAST(:place AS uuid) IS NULL";
            case VILLAGE, SUB_DISTRICT -> throw new IllegalArgumentException("No government figures for " + place.level());
        };
        return jdbc.sql("""
                SELECT (SELECT k.id FROM crops k WHERE k.crop_name = c.crop_name ORDER BY k.id LIMIT 1) AS crop_id,
                       c.crop_name, sum(g.acres) AS acres, CAST(NULL AS bigint) AS farmers
                FROM government_crop_areas g JOIN crops c ON c.id = g.crop_id JOIN districts d ON d.id = g.district_id
                WHERE g.year = :year AND (CAST(:season AS varchar) IS NULL OR g.season = :season) AND\s""" + where + """
                 GROUP BY c.crop_name
                ORDER BY acres DESC, c.crop_name""")
                .param("place", place.id()).param("year", year).param("season", name(season))
                .query(SownCrop.class).list();
    }

    private static String recorded(Place place) {
        String where = switch (place.level()) {
            case VILLAGE -> "p.village_id = CAST(:place AS uuid)";
            case SUB_DISTRICT -> "p.sub_district_id = CAST(:place AS uuid)";
            case DISTRICT -> "p.district_id = CAST(:place AS uuid)";
            case STATE -> "p.state_id = CAST(:place AS uuid)";
            case INDIA -> "CAST(:place AS uuid) IS NULL";
        };
        return """
                 FROM parcel_crop_cycles y JOIN parcels p ON p.parcel_id = y.parcel_id
                     JOIN farmer f ON f.farmer_id = p.farmer_id JOIN users u ON u.user_id = f.user_id
                     JOIN crops c ON c.id = y.crop_id
                WHERE y.is_active AND p.is_active AND u.is_active AND y.area > 0 AND y.year = :year
                  AND (CAST(:season AS varchar) IS NULL OR y.season = :season) AND\s""" + where;
    }

    private static String name(Season season) {
        return season == null ? null : season.name();
    }
}
