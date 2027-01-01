package com.farmabook.farmAbook.shop.repository;

import com.farmabook.farmAbook.shop.entity.ShopPhoto;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ShopPhotoRepository extends JpaRepository<ShopPhoto, UUID> {

    /** Everything but the picture. */
    interface Info {
        UUID getId();

        UUID getProductId();
    }

    @Query("""
            select p.id as id, p.productId as productId from ShopPhoto p
            where p.productId in :productIds order by p.createdAt, p.id""")
    List<Info> findInfo(Collection<UUID> productIds);

    long countByProductId(UUID productId);
}
