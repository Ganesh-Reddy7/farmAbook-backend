package com.farmabook.farmAbook.exchange.repository;

import com.farmabook.farmAbook.exchange.entity.ExchangeKind;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ExchangeKindRepository extends JpaRepository<ExchangeKind, String> {

    List<ExchangeKind> findByIsActiveTrueOrderByPosition();
}
