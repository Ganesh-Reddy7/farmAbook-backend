package com.farmabook.farmAbook.market.repository;

import com.farmabook.farmAbook.market.entity.MarketPayout;
import com.farmabook.farmAbook.market.enums.PayoutKind;
import com.farmabook.farmAbook.market.enums.PayoutStatus;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MarketPayoutRepository extends JpaRepository<MarketPayout, UUID> {

    @EntityGraph(attributePaths = {"payee", "order"})
    List<MarketPayout> findByOrder_IdOrderByKindAsc(UUID orderId);

    @EntityGraph(attributePaths = {"payee", "order"})
    List<MarketPayout> findByStatusOrderByCreatedAtAsc(PayoutStatus status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from MarketPayout p where p.id = :id")
    Optional<MarketPayout> lock(@Param("id") UUID id);

    long countByStatus(PayoutStatus status);

    @Query("select coalesce(sum(p.amount), 0) from MarketPayout p where p.payee.userId = :userId and p.status = 'DUE'")
    BigDecimal sumDue(@Param("userId") UUID userId);

    @Query("select coalesce(sum(p.amount), 0) from MarketPayout p where p.kind = :kind")
    BigDecimal sumByKind(@Param("kind") PayoutKind kind);
}
