package com.farmabook.farmAbook.mandi.repository;

import com.farmabook.farmAbook.mandi.entity.MandiFollow;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Set;
import java.util.UUID;

public interface MandiFollowRepository extends JpaRepository<MandiFollow, MandiFollow.Key> {

    @Query("select f.commodityId from MandiFollow f where f.userId = :userId")
    Set<UUID> findCommodityIds(@Param("userId") UUID userId);

    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO mandi_follows (user_id, commodity_id) VALUES (:userId, :commodityId)
            ON CONFLICT DO NOTHING""")
    void follow(@Param("userId") UUID userId, @Param("commodityId") UUID commodityId);

    @Modifying
    @Query("delete from MandiFollow f where f.userId = :userId and f.commodityId = :commodityId")
    void unfollow(@Param("userId") UUID userId, @Param("commodityId") UUID commodityId);
}
