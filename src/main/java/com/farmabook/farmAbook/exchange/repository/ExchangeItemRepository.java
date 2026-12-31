package com.farmabook.farmAbook.exchange.repository;

import com.farmabook.farmAbook.exchange.entity.ExchangeItem;
import com.farmabook.farmAbook.exchange.enums.ItemStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ExchangeItemRepository extends JpaRepository<ExchangeItem, UUID> {

    @EntityGraph(attributePaths = {"kind", "pincode"})
    Page<ExchangeItem> findByOwnerIdAndStatusIn(UUID ownerId, Collection<ItemStatus> statuses, Pageable pageable);

    @EntityGraph(attributePaths = {"kind", "pincode"})
    Page<ExchangeItem> findByStatusOrderByUpdatedAtDesc(ItemStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"kind", "pincode"})
    @Query("""
            select i from ExchangeItem i
            where exists (select 1 from ExchangeReport r where r.itemId = i.id and r.isHandled = false)
            order by i.createdAt""")
    Page<ExchangeItem> findReported(Pageable pageable);

    interface Nearby {
        UUID getId();

        double getDistance();
    }

    /** What others offer around a PIN code. The text is looked for in the name and in the kind, in every language. */
    @Query(nativeQuery = true, value = """
            SELECT * FROM (
                SELECT i.id AS "id",
                       2 * 6371 * asin(least(1, sqrt(
                           power(sin(radians(b.latitude - f.latitude) / 2), 2)
                           + cos(radians(f.latitude)) * cos(radians(b.latitude))
                             * power(sin(radians(b.longitude - f.longitude) / 2), 2)))) AS "distance"
                FROM exchange_items i
                JOIN exchange_kinds k ON k.code = i.kind_code
                JOIN users u ON u.user_id = i.owner_id AND u.is_active
                JOIN pincodes b ON b.pincode = i.pincode
                JOIN pincodes f ON f.pincode = :pincode
                WHERE i.status = 'ACTIVE' AND i.owner_id <> :userId
                  AND (CAST(:kind AS varchar) IS NULL OR i.kind_code = :kind)
                  AND (CAST(:type AS varchar) IS NULL
                       OR CASE WHEN :type = 'RENT' THEN i.rent_price ELSE i.sale_price END IS NOT NULL)
                  AND (CAST(:text AS varchar) IS NULL
                       OR position(lower(:text) IN lower(concat_ws(' ', i.title, k.name_en, k.name_te, k.name_hi))) > 0)
            ) near
            WHERE "distance" <= :radius ORDER BY "distance", "id" LIMIT 500""")
    List<Nearby> findNearby(UUID userId, String pincode, int radius, String kind, String type, String text);

    @EntityGraph(attributePaths = {"kind", "pincode"})
    List<ExchangeItem> findByIdIn(Collection<UUID> ids);
}
