package com.farmabook.farmAbook.shop.repository;

import com.farmabook.farmAbook.shop.entity.Shop;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ShopRepository extends JpaRepository<Shop, UUID> {

    @EntityGraph(attributePaths = "pincode")
    Optional<Shop> findByOwnerId(UUID ownerId);

    @EntityGraph(attributePaths = "pincode")
    List<Shop> findByIdIn(Collection<UUID> ids);

    interface Nearby {
        UUID getId();

        double getDistance();

        /** Codes of what it sells, separated by commas. */
        String getCategories();
    }

    /** Shops around a PIN code that have something farmers can see, the nearest first. */
    @Query(nativeQuery = true, value = """
            SELECT * FROM (
                SELECT s.id AS "id",
                       2 * 6371 * asin(least(1, sqrt(
                           power(sin(radians(b.latitude - f.latitude) / 2), 2)
                           + cos(radians(f.latitude)) * cos(radians(b.latitude))
                             * power(sin(radians(b.longitude - f.longitude) / 2), 2)))) AS "distance",
                       (SELECT string_agg(DISTINCT p.category_code, ',') FROM shop_products p
                        JOIN shop_categories c ON c.code = p.category_code
                        WHERE p.shop_id = s.id AND p.status = 'ACTIVE' AND p.stock > 0
                          AND (p.expires_on IS NULL OR p.expires_on > :today)
                          AND (c.licence_code IS NULL OR EXISTS (
                               SELECT 1 FROM shop_licences l WHERE l.shop_id = s.id AND l.type_code = c.licence_code
                                 AND l.active_until >= :today))) AS "categories"
                FROM shops s
                JOIN users u ON u.user_id = s.owner_id AND u.is_active
                JOIN shop_licences bl ON bl.shop_id = s.id AND bl.type_code = 'BUSINESS' AND bl.active_until >= :today
                JOIN pincodes b ON b.pincode = s.pincode
                JOIN pincodes f ON f.pincode = :pincode
                WHERE s.is_open
                  AND (CAST(:text AS varchar) IS NULL OR position(lower(:text) IN lower(concat_ws(' ', s.name, s.about))) > 0)
            ) near
            WHERE "distance" <= :radius AND "categories" IS NOT NULL
              AND (CAST(:category AS varchar) IS NULL OR :category = ANY (string_to_array("categories", ',')))
            ORDER BY "distance", "id" LIMIT :size OFFSET :start""")
    List<Nearby> findNearby(String pincode, int radius, String category, String text, LocalDate today, int size,
                            int start);
}
