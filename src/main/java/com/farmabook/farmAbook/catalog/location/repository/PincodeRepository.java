package com.farmabook.farmAbook.catalog.location.repository;

import com.farmabook.farmAbook.catalog.location.entity.Pincode;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;

public interface PincodeRepository extends JpaRepository<Pincode, String> {

    /** Two people can ask for the same new PIN code at the same moment. */
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO pincodes (pincode, place, district, state, latitude, longitude, source)
            VALUES (:pincode, :place, :district, :state, :latitude, :longitude, 'API')
            ON CONFLICT (pincode) DO NOTHING""")
    void add(String pincode, String place, String district, String state, BigDecimal latitude, BigDecimal longitude);

    /** The middle of the PIN codes that begin with the same digits, as those are next to each other. */
    @Query(nativeQuery = true, value = """
            SELECT avg(latitude) AS "latitude", avg(longitude) AS "longitude"
            FROM pincodes WHERE pincode LIKE :start || '%'""")
    Position findMiddle(String start);

    interface Position {
        BigDecimal getLatitude();
        BigDecimal getLongitude();
    }
}
