package com.farmabook.farmAbook.livestock.repository;

import com.farmabook.farmAbook.livestock.entity.LivestockKind;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LivestockKindRepository extends JpaRepository<LivestockKind, String> {

    List<LivestockKind> findByIsActiveTrueOrderByPosition();
}
