package com.farmabook.farmAbook.mandi.repository;

import com.farmabook.farmAbook.mandi.entity.MandiCommodity;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface MandiCommodityRepository extends JpaRepository<MandiCommodity, UUID> {

    @EntityGraph(attributePaths = "crop")
    List<MandiCommodity> findWithCropByIdIn(Collection<UUID> ids);
}
