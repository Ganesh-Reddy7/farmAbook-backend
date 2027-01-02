package com.farmabook.farmAbook.livestock.repository;

import com.farmabook.farmAbook.livestock.entity.LivestockWanted;
import com.farmabook.farmAbook.livestock.enums.ListingStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface LivestockWantedRepository extends JpaRepository<LivestockWanted, UUID> {

    @EntityGraph(attributePaths = {"kind", "breed", "pincode"})
    Page<LivestockWanted> findByOwnerIdAndStatusIn(UUID ownerId, Collection<ListingStatus> statuses, Pageable pageable);

    @EntityGraph(attributePaths = {"kind", "breed", "pincode"})
    Page<LivestockWanted> findByStatusOrderByUpdatedAtDesc(ListingStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"kind", "breed", "pincode"})
    @Query("""
            select w from LivestockWanted w
            where exists (select 1 from LivestockReport r where r.wantedId = w.id and r.isHandled = false)
            order by w.createdAt""")
    Page<LivestockWanted> findReported(Pageable pageable);

    @EntityGraph(attributePaths = {"kind", "breed", "pincode"})
    List<LivestockWanted> findByIdIn(Collection<UUID> ids);

    long countByOwnerIdAndStatusIn(UUID ownerId, Collection<ListingStatus> statuses);

    /** What others want around a PIN code. */
    @Query(nativeQuery = true, value = """
            SELECT * FROM (
                SELECT w.id AS "id",\s""" + Nearby.DISTANCE + """
                 AS "distance"
                FROM livestock_wanted w
                JOIN users u ON u.user_id = w.owner_id AND u.is_active
                JOIN pincodes b ON b.pincode = w.pincode
                JOIN pincodes a ON a.pincode = :pincode
                WHERE w.status = 'ACTIVE' AND w.expires_on >= :today AND w.owner_id <> :userId
                  AND (CAST(:kind AS varchar) IS NULL OR w.kind_code = :kind)
            ) near
            WHERE "distance" <= :radius ORDER BY "distance", "id" LIMIT 500""")
    List<Nearby> findNearby(UUID userId, String pincode, int radius, String kind, LocalDate today);

    /** Who wants exactly such an animal and is near enough to it, the nearest first. */
    @Query(nativeQuery = true, value = """
            SELECT * FROM (
                SELECT w.id AS "id", w.radius_km,\s""" + Nearby.DISTANCE + """
                 AS "distance"
                FROM livestock_animals x
                JOIN livestock_wanted w ON w.kind_code = x.kind_code
                JOIN users u ON u.user_id = w.owner_id AND u.is_active
                JOIN pincodes a ON a.pincode = x.pincode
                JOIN pincodes b ON b.pincode = w.pincode
                WHERE x.id = :animalId AND w.status = 'ACTIVE' AND w.expires_on >= :today AND w.owner_id <> x.owner_id
                  AND (w.breed_code IS NULL OR w.breed_code = x.breed_code)
                  AND (w.sex IS NULL OR x.sex IN (w.sex, 'MIXED'))
                  AND (w.min_milk IS NULL OR x.milk_litres >= w.min_milk)
                  AND (w.max_price IS NULL OR\s""" + Nearby.EACH + """
                 <= w.max_price)
            ) near
            WHERE "distance" <= radius_km ORDER BY "distance", "id" LIMIT 200""")
    List<Nearby> findMatching(UUID animalId, LocalDate today);

    @Query("select w.id from LivestockWanted w where w.status in ('ACTIVE', 'PAUSED') and w.expiresOn < :today")
    List<UUID> findEnded(LocalDate today);

    @Query("""
            select w.id from LivestockWanted w
            where w.status = 'ACTIVE' and w.isEndTold = false and w.expiresOn between :today and :until""")
    List<UUID> findEnding(LocalDate today, LocalDate until);
}
