package com.farmabook.farmAbook.weather.service;

import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.weather.dto.WeatherDTO.Place;
import com.farmabook.farmAbook.weather.dto.WeatherDTO.PlaceKind;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/** Positions of the places of a farmer. A mandal without one has the position of its district. */
@Component
public class WeatherPlaces {

    record Spot(Place place, double latitude, double longitude) {
    }

    private final JdbcTemplate jdbc;

    public WeatherPlaces(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Where the farmer lives, then the other mandals with their land. */
    List<Spot> ofFarmer(UUID farmerId) {
        return jdbc.query("""
                SELECT m.id, d.id, coalesce(m.name_en, d.name_en), d.name_en, min(p.sort) AS first,
                       coalesce(m.latitude, d.latitude), coalesce(m.longitude, d.longitude)
                FROM (SELECT district_id, sub_district_id, 0 AS sort FROM farmer WHERE farmer_id = ?
                      UNION ALL
                      SELECT district_id, sub_district_id, 1 FROM parcels WHERE farmer_id = ? AND is_active) p
                LEFT JOIN sub_districts m ON m.id = p.sub_district_id
                JOIN districts d ON d.id = coalesce(m.district_id, p.district_id)
                WHERE coalesce(m.latitude, d.latitude) IS NOT NULL
                GROUP BY m.id, d.id
                ORDER BY first, 3""",
                (rs, i) -> new Spot(new Place(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class),
                        rs.getString(3), rs.getString(4), rs.getInt(5) == 0 ? PlaceKind.HOME : PlaceKind.LAND),
                        rs.getDouble(6), rs.getDouble(7)),
                farmerId, farmerId);
    }

    /** Whether a farmer lives or has land there. */
    boolean hasFarmers(UUID subDistrictId, UUID districtId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM (SELECT district_id, sub_district_id FROM farmer
                                              UNION ALL
                                              SELECT district_id, sub_district_id FROM parcels WHERE is_active) p
                               WHERE CASE WHEN ?::uuid IS NULL THEN p.sub_district_id IS NULL AND p.district_id = ?
                                          ELSE p.sub_district_id = ? END)""",
                Boolean.class, subDistrictId, districtId, subDistrictId));
    }

    /** @param subDistrictId null for the whole district, then districtId is needed */
    Spot find(UUID subDistrictId, UUID districtId) {
        return jdbc.query("""
                SELECT m.id, d.id, coalesce(m.name_en, d.name_en), d.name_en,
                       coalesce(m.latitude, d.latitude), coalesce(m.longitude, d.longitude)
                FROM districts d LEFT JOIN sub_districts m ON m.district_id = d.id AND m.id = ?
                WHERE coalesce(m.latitude, d.latitude) IS NOT NULL
                  AND CASE WHEN ?::uuid IS NULL THEN d.id = ? ELSE m.id IS NOT NULL END""",
                (rs, i) -> new Spot(new Place(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class),
                        rs.getString(3), rs.getString(4), PlaceKind.OTHER), rs.getDouble(5), rs.getDouble(6)),
                subDistrictId, subDistrictId, districtId).stream().findFirst()
                .orElseThrow(() -> new BusinessRuleException("There is no weather for this place"));
    }
}
