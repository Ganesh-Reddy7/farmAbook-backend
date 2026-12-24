package com.farmabook.farmAbook.market.repository;

import com.farmabook.farmAbook.market.entity.MarketPayment;
import com.farmabook.farmAbook.market.enums.PaymentStatus;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MarketPaymentRepository extends JpaRepository<MarketPayment, UUID> {

    Optional<MarketPayment> findFirstByOrder_IdOrderBySubmittedAtDesc(UUID orderId);

    @EntityGraph(attributePaths = {"order.buyer"})
    List<MarketPayment> findByStatusOrderBySubmittedAtAsc(PaymentStatus status, Pageable pageable);

    boolean existsByReferenceIgnoreCaseAndStatusNot(String reference, PaymentStatus status);

    long countByStatus(PaymentStatus status);

    @Query("select coalesce(sum(p.amount), 0) from MarketPayment p where p.status = :status")
    BigDecimal sumByStatus(@Param("status") PaymentStatus status);
}
