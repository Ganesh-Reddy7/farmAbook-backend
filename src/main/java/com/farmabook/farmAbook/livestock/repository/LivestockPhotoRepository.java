package com.farmabook.farmAbook.livestock.repository;

import com.farmabook.farmAbook.livestock.entity.LivestockPhoto;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface LivestockPhotoRepository extends JpaRepository<LivestockPhoto, UUID> {

    /** Everything but the picture. */
    interface Info {

        UUID getId();

        UUID getAnimalId();
    }

    @Query("""
            select p.id as id, p.animalId as animalId from LivestockPhoto p
            where p.animalId in :animalIds order by p.createdAt, p.id""")
    List<Info> findInfo(Collection<UUID> animalIds);

    long countByAnimalId(UUID animalId);
}
