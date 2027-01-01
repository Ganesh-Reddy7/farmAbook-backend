package com.farmabook.farmAbook.storage.repository;

import com.farmabook.farmAbook.storage.entity.Storage;
import com.farmabook.farmAbook.storage.enums.StorageStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface StorageRepository extends JpaRepository<Storage, UUID> {

    @EntityGraph(attributePaths = {"type", "pincode"})
    List<Storage> findByOwnerIdOrderByCreatedAt(UUID ownerId);

    @EntityGraph(attributePaths = {"type", "pincode"})
    Page<Storage> findByStatusOrderBySubmittedAtAsc(StorageStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"type", "pincode"})
    List<Storage> findByIdIn(Collection<UUID> ids);

    long countByStatus(StorageStatus status);

    interface Nearby {
        UUID getId();

        double getDistance();
    }

    /** Storages around a PIN code that take bookings. The text is looked for in the name, the goods and the kind. */
    @Query(nativeQuery = true, value = """
            SELECT * FROM (
                SELECT s.id AS "id",
                       2 * 6371 * asin(least(1, sqrt(
                           power(sin(radians(b.latitude - f.latitude) / 2), 2)
                           + cos(radians(f.latitude)) * cos(radians(b.latitude))
                             * power(sin(radians(b.longitude - f.longitude) / 2), 2)))) AS "distance"
                FROM storages s
                JOIN storage_types t ON t.code = s.type_code
                JOIN users u ON u.user_id = s.owner_id AND u.is_active
                JOIN pincodes b ON b.pincode = s.pincode
                JOIN pincodes f ON f.pincode = :pincode
                WHERE s.status = 'APPROVED' AND s.is_open
                  AND (CAST(:type AS varchar) IS NULL OR s.type_code = :type)
                  AND (CAST(:text AS varchar) IS NULL OR position(lower(:text) IN lower(
                          concat_ws(' ', s.name, s.goods, t.name_en, t.name_te, t.name_hi))) > 0)
            ) near
            WHERE "distance" <= :radius ORDER BY "distance", "id" LIMIT 500""")
    List<Nearby> findNearby(String pincode, int radius, String type, String text);
}
