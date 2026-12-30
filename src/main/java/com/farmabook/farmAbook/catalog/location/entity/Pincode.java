package com.farmabook.farmAbook.catalog.location.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/** Where a PIN code is, usually right within some kilometres. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "pincodes")
public class Pincode {

    @Id
    @Column(length = 6)
    private String pincode;

    @Column(nullable = false, length = 100)
    private String place;

    @Column(nullable = false, length = 100)
    private String district;

    @Column(nullable = false, length = 100)
    private String state;

    @Column(nullable = false, precision = 6, scale = 3)
    private BigDecimal latitude;

    @Column(nullable = false, precision = 6, scale = 3)
    private BigDecimal longitude;

    /** GEONAMES, or API when it was asked later. */
    @Column(nullable = false, length = 10)
    private String source;

    /** Kilometres in a straight line. The other one can be a proxy without fields, so only its getters are used. */
    public double distanceTo(Pincode other) {
        double lat1 = Math.toRadians(latitude.doubleValue());
        double lat2 = Math.toRadians(other.getLatitude().doubleValue());
        double lon = Math.toRadians(other.getLongitude().subtract(longitude).doubleValue());
        double a = Math.pow(Math.sin((lat2 - lat1) / 2), 2)
                + Math.cos(lat1) * Math.cos(lat2) * Math.pow(Math.sin(lon / 2), 2);
        return 2 * 6371 * Math.asin(Math.min(1, Math.sqrt(a)));
    }
}
