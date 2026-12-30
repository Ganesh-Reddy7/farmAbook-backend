package com.farmabook.farmAbook.booking.repository;

import com.farmabook.farmAbook.booking.entity.ServiceOffering;
import com.farmabook.farmAbook.booking.enums.OfferingStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ServiceOfferingRepository extends JpaRepository<ServiceOffering, UUID> {

    @EntityGraph(attributePaths = {"type"})
    List<ServiceOffering> findByProvider_UserId(UUID providerId);

    Optional<ServiceOffering> findByProvider_UserIdAndType_Code(UUID providerId, String typeCode);

    @EntityGraph(attributePaths = {"provider.base", "type"})
    Page<ServiceOffering> findByStatusOrderBySubmittedAtAsc(OfferingStatus status, Pageable pageable);

    long countByStatus(OfferingStatus status);

    interface Nearby {
        UUID getId();
        double getDistance();
    }

    /** Whose machines come to this PIN code, nearest first. Closed accounts are left out. */
    @Query(nativeQuery = true, value = """
            SELECT * FROM (
                SELECT o.id AS "id", p.radius_km,
                       2 * 6371 * asin(least(1, sqrt(
                           power(sin(radians(b.latitude - f.latitude) / 2), 2)
                           + cos(radians(f.latitude)) * cos(radians(b.latitude))
                             * power(sin(radians(b.longitude - f.longitude) / 2), 2)))) AS "distance"
                FROM service_offerings o
                JOIN service_providers p ON p.user_id = o.provider_id
                JOIN users u ON u.user_id = p.user_id AND u.is_active
                JOIN pincodes b ON b.pincode = p.pincode
                JOIN pincodes f ON f.pincode = :pincode
                WHERE o.type_code = :type AND o.status = 'APPROVED' AND o.is_open
                  AND (CAST(:work AS varchar) IS NULL
                       OR EXISTS (SELECT 1 FROM service_prices s WHERE s.offering_id = o.id AND s.work_code = :work))
            ) near
            WHERE "distance" <= radius_km ORDER BY "distance", "id" LIMIT 200""")
    List<Nearby> findNearby(String type, String work, String pincode);

    @EntityGraph(attributePaths = {"provider.base", "type"})
    List<ServiceOffering> findByIdIn(List<UUID> ids);
}
