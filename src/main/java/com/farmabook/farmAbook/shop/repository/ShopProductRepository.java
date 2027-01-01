package com.farmabook.farmAbook.shop.repository;

import com.farmabook.farmAbook.shop.entity.ShopProduct;
import com.farmabook.farmAbook.shop.enums.ProductStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ShopProductRepository extends JpaRepository<ShopProduct, UUID> {

    @EntityGraph(attributePaths = {"category", "shop.pincode"})
    List<ShopProduct> findByIdIn(Collection<UUID> ids);

    @EntityGraph(attributePaths = {"category", "shop.pincode"})
    @Query("""
            select p from ShopProduct p where p.shop.id = :shopId and p.status <> 'CLOSED'
              and (:category is null or p.category.code = :category)
              and (:text is null or locate(lower(cast(:text as string)), lower(concat(p.name, ' ', coalesce(p.brand, '')))) > 0)""")
    Page<ShopProduct> findOfShop(UUID shopId, String category, String text, Pageable pageable);

    long countByShop_IdAndStatusNot(UUID shopId, ProductStatus status);

    @EntityGraph(attributePaths = {"category", "shop.pincode"})
    Page<ShopProduct> findByStatusOrderByUpdatedAtDesc(ProductStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"category", "shop.pincode"})
    @Query("""
            select p from ShopProduct p where p.status <> 'REMOVED'
              and exists (select 1 from ShopReport r where r.productId = p.id and r.isHandled = false)""")
    Page<ShopProduct> findReported(Pageable pageable);

    interface Nearby {
        UUID getId();

        double getDistance();
    }

    /**
     * Products farmers can order, around a PIN code. With a shop only its own, however far it is and also when they are
     * sold out. The text is looked for in everything a farmer may type.
     */
    @Query(nativeQuery = true, value = """
            SELECT "id", "distance" FROM (
                SELECT p.id AS "id", p.name, p.price, p.created_at, p.stock,
                       CASE WHEN s.rating_count > 0 THEN s.rating_total * 1.0 / s.rating_count END AS rating,
                       p.pickup_only, s.delivery_km,
                       2 * 6371 * asin(least(1, sqrt(
                           power(sin(radians(b.latitude - f.latitude) / 2), 2)
                           + cos(radians(f.latitude)) * cos(radians(b.latitude))
                             * power(sin(radians(b.longitude - f.longitude) / 2), 2)))) AS "distance"
                FROM shop_products p
                JOIN shops s ON s.id = p.shop_id
                JOIN shop_categories c ON c.code = p.category_code
                JOIN users u ON u.user_id = s.owner_id AND u.is_active
                JOIN shop_licences bl ON bl.shop_id = s.id AND bl.type_code = 'BUSINESS' AND bl.active_until >= :today
                JOIN pincodes b ON b.pincode = s.pincode
                JOIN pincodes f ON f.pincode = :pincode
                WHERE p.status = 'ACTIVE' AND s.is_open
                  AND (p.stock > 0 OR CAST(:shop AS uuid) IS NOT NULL)
                  AND (p.expires_on IS NULL OR p.expires_on > :today)
                  AND (c.licence_code IS NULL OR EXISTS (
                       SELECT 1 FROM shop_licences l WHERE l.shop_id = s.id AND l.type_code = c.licence_code
                         AND l.active_until >= :today))
                  AND (CAST(:shop AS uuid) IS NULL OR s.id = CAST(:shop AS uuid))
                  AND (CAST(:category AS varchar) IS NULL OR p.category_code = :category)
                  AND (CAST(:text AS varchar) IS NULL OR position(lower(:text) IN lower(
                          concat_ws(' ', p.name, p.brand, p.composition, p.used_for, s.name,
                                    c.name_en, c.name_te, c.name_hi))) > 0)
            ) near
            WHERE (CAST(:shop AS uuid) IS NOT NULL OR "distance" <= :radius)
              AND (NOT :delivered OR (NOT pickup_only AND delivery_km >= "distance"))
            ORDER BY stock = 0,
                     CASE WHEN :sort = 'CHEAPEST' THEN price END,
                     CASE WHEN :sort = 'BEST_RATED' THEN rating END DESC NULLS LAST,
                     CASE WHEN :sort = 'NEWEST' THEN created_at END DESC,
                     round(CAST("distance" AS numeric)), name, "id"
            LIMIT :size OFFSET :start""")
    List<Nearby> findNearby(String pincode, int radius, String shop, String category, String text, boolean delivered,
                            String sort, LocalDate today, int size, int start);
}
