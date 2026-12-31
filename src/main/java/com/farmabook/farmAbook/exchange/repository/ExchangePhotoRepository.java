package com.farmabook.farmAbook.exchange.repository;

import com.farmabook.farmAbook.exchange.entity.ExchangePhoto;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ExchangePhotoRepository extends JpaRepository<ExchangePhoto, UUID> {

    /** Everything but the picture. */
    interface Info {
        UUID getId();

        UUID getItemId();
    }

    @Query("select p.id as id, p.itemId as itemId from ExchangePhoto p where p.itemId in :itemIds order by p.createdAt, p.id")
    List<Info> findInfo(Collection<UUID> itemIds);

    long countByItemId(UUID itemId);
}
