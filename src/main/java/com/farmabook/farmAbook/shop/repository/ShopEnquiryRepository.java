package com.farmabook.farmAbook.shop.repository;

import com.farmabook.farmAbook.shop.entity.ShopEnquiry;
import com.farmabook.farmAbook.shop.enums.EnquiryStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ShopEnquiryRepository extends JpaRepository<ShopEnquiry, UUID> {

    @Query(nativeQuery = true, value = "SELECT nextval('shop_enquiry_number_seq')")
    long nextNumber();

    @EntityGraph(attributePaths = {"product.shop.pincode", "product.category"})
    Page<ShopEnquiry> findByFarmerIdAndStatusIn(UUID farmerId, Collection<EnquiryStatus> statuses, Pageable pageable);

    @EntityGraph(attributePaths = {"product.shop.pincode", "product.category"})
    Page<ShopEnquiry> findByProduct_Shop_OwnerIdAndStatusIn(
            UUID ownerId, Collection<EnquiryStatus> statuses, Pageable pageable);

    boolean existsByProduct_IdAndFarmerIdAndStatusIn(UUID productId, UUID farmerId, Collection<EnquiryStatus> statuses);

    long countByFarmerIdAndStatus(UUID farmerId, EnquiryStatus status);

    long countByProduct_Shop_OwnerIdAndStatus(UUID ownerId, EnquiryStatus status);

    @Query("""
            select e.id from ShopEnquiry e
            where (e.status = 'OPEN' and e.createdAt < :before) or (e.status = 'ANSWERED' and e.validUntil < :today)""")
    List<UUID> findOver(LocalDateTime before, LocalDate today);
}
