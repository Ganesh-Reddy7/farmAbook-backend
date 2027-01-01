package com.farmabook.farmAbook.shop.repository;

import com.farmabook.farmAbook.shop.entity.ShopLicence;
import com.farmabook.farmAbook.shop.enums.LicenceStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ShopLicenceRepository extends JpaRepository<ShopLicence, UUID> {

    List<ShopLicence> findByShop_Id(UUID shopId);

    Optional<ShopLicence> findByShop_IdAndType_Code(UUID shopId, String typeCode);

    @EntityGraph(attributePaths = {"shop.pincode", "type"})
    Page<ShopLicence> findByStatusOrderBySubmittedAtAsc(LicenceStatus status, Pageable pageable);

    long countByStatus(LicenceStatus status);

    @Query("""
            select l.id from ShopLicence l
            where l.status = 'APPROVED' and l.validUntil between :today and :soon
              and (l.endTold is null or l.endTold <> l.validUntil)""")
    List<UUID> findEnding(LocalDate today, LocalDate soon);
}
