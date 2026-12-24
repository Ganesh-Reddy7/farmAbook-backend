package com.farmabook.farmAbook.market.repository;

import com.farmabook.farmAbook.market.entity.MarketDispute;
import com.farmabook.farmAbook.market.enums.DisputeStatus;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MarketDisputeRepository extends JpaRepository<MarketDispute, UUID> {

    @EntityGraph(attributePaths = {"openedBy"})
    List<MarketDispute> findByStatusOrderByCreatedAtAsc(DisputeStatus status, Pageable pageable);

    long countByStatus(DisputeStatus status);
}
