package com.farmabook.farmAbook.market.repository;

import com.farmabook.farmAbook.market.entity.MarketOrder;
import com.farmabook.farmAbook.market.enums.OrderStatus;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MarketOrderRepository extends JpaRepository<MarketOrder, UUID> {

    @EntityGraph(attributePaths = {"buyer", "crop", "state"})
    Page<MarketOrder> findByBuyer_UserIdAndStatusInOrderByCreatedAtDesc(
            UUID buyerId, Collection<OrderStatus> statuses, Pageable pageable);

    @EntityGraph(attributePaths = {"buyer", "crop", "state"})
    @Query("""
            select o from MarketOrder o
            where o.status in :statuses
              and exists (select 1 from MarketOrderItem i where i.order = o and i.seller.userId = :sellerId)
            order by o.createdAt desc""")
    Page<MarketOrder> findBySeller(@Param("sellerId") UUID sellerId,
                                   @Param("statuses") Collection<OrderStatus> statuses, Pageable pageable);

    @EntityGraph(attributePaths = {"buyer", "crop", "state"})
    Page<MarketOrder> findByStatusInOrderByUpdatedAtAsc(Collection<OrderStatus> statuses, Pageable pageable);

    /** Every change of an order starts here, so two people cannot change it at the same moment. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from MarketOrder o where o.id = :id")
    Optional<MarketOrder> lock(@Param("id") UUID id);

    @Query("select o.id from MarketOrder o where o.status in :statuses and o.dueAt < :now")
    List<UUID> findOverdue(@Param("statuses") Collection<OrderStatus> statuses, @Param("now") LocalDateTime now);

    /** Orders whose next step is the user's. */
    @Query("""
            select count(distinct o) from MarketOrder o join o.items i left join i.transport t
            where (o.buyer.userId = :userId and (o.status in ('AWAITING_PAYMENT', 'IN_TRANSIT')
                       or (o.status = 'PAID' and i.status = 'ACCEPTED'
                           and (t is null or t.status not in ('ACCEPTED', 'STARTED', 'COMPLETED')))))
               or (i.seller.userId = :userId and ((o.status = 'AWAITING_FARMERS' and i.status = 'PENDING')
                       or (o.status = 'PICKUP_SCHEDULED' and i.status = 'ACCEPTED')
                       or (o.status = 'PAID' and i.status = 'ACCEPTED' and t.status in ('ACCEPTED', 'STARTED', 'COMPLETED'))))""")
    long countToDo(@Param("userId") UUID userId);

    long countByStatusNotIn(Collection<OrderStatus> statuses);

    @Query("select o from MarketOrder o where exists (select 1 from MarketOrderItem i where i.order = o and i.transport.id = :bookingId)")
    List<MarketOrder> findByTransport(@Param("bookingId") UUID bookingId);

    interface CropSales {
        UUID getCropId();
        BigDecimal getQuantity();
        BigDecimal getAmount();
    }

    @Query(nativeQuery = true, value = """
            SELECT o.crop_id AS "cropId", sum(i.quantity) AS "quantity", sum(i.amount) AS "amount"
            FROM market_orders o JOIN market_order_items i ON i.order_id = o.id AND i.status = 'DELIVERED'
            GROUP BY o.crop_id ORDER BY sum(i.amount) DESC LIMIT 5""")
    List<CropSales> findTopCrops();

    interface RegionDemand {
        String getDistrict();
        String getState();
        long getOrders();
        BigDecimal getQuantity();
    }

    /** Where buyers order from, counting every order that was not cancelled. */
    @Query(nativeQuery = true, value = """
            SELECT d.name_en AS "district", s.name_en AS "state", count(DISTINCT o.id) AS "orders",
                   sum(i.quantity) AS "quantity"
            FROM market_orders o
            JOIN market_order_items i ON i.order_id = o.id AND i.status NOT IN ('DECLINED', 'CANCELLED')
            JOIN market_listings l ON l.id = i.listing_id
            JOIN districts d ON d.id = l.district_id JOIN states s ON s.id = l.state_id
            WHERE o.status <> 'CANCELLED'
            GROUP BY d.id, d.name_en, s.name_en ORDER BY sum(i.quantity) DESC LIMIT 5""")
    List<RegionDemand> findTopRegions();

    interface MonthSales {
        LocalDate getMonth();
        long getOrders();
        BigDecimal getAmount();
    }

    @Query(nativeQuery = true, value = """
            SELECT CAST(date_trunc('month', o.created_at) AS date) AS "month", count(DISTINCT o.id) AS "orders",
                   sum(i.amount) AS "amount"
            FROM market_orders o JOIN market_order_items i ON i.order_id = o.id AND i.status = 'DELIVERED'
            WHERE o.created_at >= :since GROUP BY 1 ORDER BY 1""")
    List<MonthSales> findMonths(@Param("since") LocalDateTime since);
}
