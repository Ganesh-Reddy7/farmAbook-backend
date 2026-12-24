package com.farmabook.farmAbook.market.repository;

import com.farmabook.farmAbook.market.entity.MarketVerification;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MarketVerificationRepository extends JpaRepository<MarketVerification, UUID> {

    List<MarketVerification> findAllByOrderBySubmittedAtAsc(Pageable pageable);
}
