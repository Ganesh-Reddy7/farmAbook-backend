package com.farmabook.farmAbook.livestock.repository;

import java.util.UUID;

/** A listing and how far away it is. */
public interface Nearby {

    /** Kilometres between the PIN codes a and b in a straight line. */
    String DISTANCE = """
            2 * 6371 * asin(least(1, sqrt(
                power(sin(radians(b.latitude - a.latitude) / 2), 2)
                + cos(radians(a.latitude)) * cos(radians(b.latitude))
                  * power(sin(radians(b.longitude - a.longitude) / 2), 2))))""";

    /** What one of the animals x costs. */
    String EACH = "(CASE WHEN x.price_for = 'ALL' THEN x.price / greatest(x.quantity, 1) ELSE x.price END)";

    UUID getId();

    double getDistance();
}
