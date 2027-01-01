package com.farmabook.farmAbook.shop.repository;

import com.farmabook.farmAbook.shop.entity.ShopOrder;
import com.farmabook.farmAbook.shop.enums.OrderStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ShopOrderRepository extends JpaRepository<ShopOrder, UUID> {

    @Query(nativeQuery = true, value = "SELECT nextval('shop_order_number_seq')")
    long nextNumber();

    @EntityGraph(attributePaths = {"shop.pincode", "pincode"})
    Page<ShopOrder> findByFarmerIdAndStatusIn(UUID farmerId, Collection<OrderStatus> statuses, Pageable pageable);

    @EntityGraph(attributePaths = {"shop.pincode", "pincode"})
    Page<ShopOrder> findByShop_OwnerIdAndStatusIn(UUID ownerId, Collection<OrderStatus> statuses, Pageable pageable);

    long countByFarmerIdAndStatus(UUID farmerId, OrderStatus status);

    long countByFarmerIdAndStatusIn(UUID farmerId, Collection<OrderStatus> statuses);

    long countByShop_OwnerIdAndStatusIn(UUID ownerId, Collection<OrderStatus> statuses);

    /** Orders without an answer, and accepted ones nobody finished. Machines may take longer. */
    @Query("""
            select o.id from ShopOrder o
            where (o.status = 'PLACED' and o.answerBy < :now)
               or (o.status in ('ACCEPTED', 'READY')
                   and ((o.enquiryId is null and o.updatedAt < :goods) or o.updatedAt < :machines))""")
    List<UUID> findForgotten(LocalDateTime now, LocalDateTime goods, LocalDateTime machines);

    @Query("""
            select o.id from ShopOrder o join User u on u.userId = o.farmerId or u.userId = o.shop.ownerId
            where u.isActive = false and o.status in ('PLACED', 'ACCEPTED', 'READY')""")
    List<UUID> findOfClosedAccounts();
}
