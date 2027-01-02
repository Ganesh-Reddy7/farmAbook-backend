package com.farmabook.farmAbook.livestock.repository;

import com.farmabook.farmAbook.livestock.entity.LivestockAnimal;
import com.farmabook.farmAbook.livestock.enums.ListingStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface LivestockAnimalRepository extends JpaRepository<LivestockAnimal, UUID> {

    @EntityGraph(attributePaths = {"kind", "breed", "pincode"})
    Page<LivestockAnimal> findByOwnerIdAndStatusIn(UUID ownerId, Collection<ListingStatus> statuses, Pageable pageable);

    @EntityGraph(attributePaths = {"kind", "breed", "pincode"})
    Page<LivestockAnimal> findByStatusOrderByUpdatedAtDesc(ListingStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"kind", "breed", "pincode"})
    @Query("""
            select x from LivestockAnimal x
            where exists (select 1 from LivestockReport r where r.animalId = x.id and r.isHandled = false)
            order by x.createdAt""")
    Page<LivestockAnimal> findReported(Pageable pageable);

    @EntityGraph(attributePaths = {"kind", "breed", "pincode"})
    List<LivestockAnimal> findByIdIn(Collection<UUID> ids);

    long countByOwnerIdAndStatusIn(UUID ownerId, Collection<ListingStatus> statuses);

    /** What others sell around a PIN code. A group of both sexes fits every sex. */
    @Query(nativeQuery = true, value = """
            SELECT * FROM (
                SELECT x.id AS "id",\s""" + Nearby.DISTANCE + """
                 AS "distance"
                FROM livestock_animals x
                JOIN livestock_kinds k ON k.code = x.kind_code
                LEFT JOIN livestock_breeds r ON r.code = x.breed_code
                JOIN users u ON u.user_id = x.owner_id AND u.is_active
                JOIN pincodes b ON b.pincode = x.pincode
                JOIN pincodes a ON a.pincode = :pincode
                WHERE x.status = 'ACTIVE' AND x.expires_on >= :today AND x.owner_id <> :userId
                  AND (CAST(:kind AS varchar) IS NULL OR x.kind_code = :kind)
                  AND (CAST(:breed AS varchar) IS NULL OR x.breed_code = :breed)
                  AND (CAST(:sex AS varchar) IS NULL OR x.sex IN (:sex, 'MIXED'))
                  AND (CAST(:minMilk AS numeric) IS NULL OR x.milk_litres >= :minMilk)
                  AND (CAST(:maxPrice AS numeric) IS NULL OR\s""" + Nearby.EACH + """
                 <= :maxPrice)
                  AND (CAST(:text AS varchar) IS NULL
                       OR position(lower(:text) IN lower(concat_ws(' ', r.name_en, k.name_en, r.name_te, k.name_te,
                                                                   r.name_hi, k.name_hi, x.description))) > 0)
            ) near
            WHERE "distance" <= :radius ORDER BY "distance", "id" LIMIT 500""")
    List<Nearby> findNearby(UUID userId, String pincode, int radius, String kind, String breed, String sex,
                            BigDecimal minMilk, BigDecimal maxPrice, String text, LocalDate today);

    @Query("select x.id from LivestockAnimal x where x.status in ('ACTIVE', 'PAUSED') and x.expiresOn < :today")
    List<UUID> findEnded(LocalDate today);

    @Query("""
            select x.id from LivestockAnimal x
            where x.status = 'ACTIVE' and x.isEndTold = false and x.expiresOn between :today and :until""")
    List<UUID> findEnding(LocalDate today, LocalDate until);
}
