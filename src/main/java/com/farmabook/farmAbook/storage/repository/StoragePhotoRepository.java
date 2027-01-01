package com.farmabook.farmAbook.storage.repository;

import com.farmabook.farmAbook.storage.entity.StoragePhoto;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface StoragePhotoRepository extends JpaRepository<StoragePhoto, UUID> {

    /** Everything but the picture. */
    interface Info {
        UUID getId();

        UUID getStorageId();
    }

    @Query("""
            select p.id as id, p.storageId as storageId from StoragePhoto p
            where p.storageId in :storageIds order by p.createdAt, p.id""")
    List<Info> findInfo(Collection<UUID> storageIds);

    long countByStorageId(UUID storageId);
}
