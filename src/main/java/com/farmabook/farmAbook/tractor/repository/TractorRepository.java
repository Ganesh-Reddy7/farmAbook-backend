package com.farmabook.farmAbook.tractor.repository;

import com.farmabook.farmAbook.tractor.entity.Tractor;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface TractorRepository extends JpaRepository<Tractor, Long> {
    List<Tractor> findByFarmerId(Long farmerId);

    interface Owned {
        UUID getUserId();
        long getTractors();
    }

    /** Usable tractors, the same as {@link Tractor#isActive()}. */
    @Query("""
            select t.farmer.user.userId as userId, count(t) as tractors
            from Tractor t
            where t.farmer.user.userId in :userIds and (t.status is null or lower(t.status) = 'active')
            group by t.farmer.user.userId""")
    List<Owned> countActive(Collection<UUID> userIds);
}
