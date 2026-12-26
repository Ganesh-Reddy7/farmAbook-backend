package com.farmabook.farmAbook.market.repository;

import com.farmabook.farmAbook.market.entity.MarketListingFile;
import com.farmabook.farmAbook.market.enums.ListingFileKind;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface MarketListingFileRepository extends JpaRepository<MarketListingFile, UUID> {

    /** Everything but the picture, without reports that are no longer true. */
    interface FileInfo {
        UUID getId();
        UUID getListingId();
        ListingFileKind getKind();
    }

    @Query("""
            select f.id as id, f.listingId as listingId, f.kind as kind from MarketListingFile f
            where f.listingId in :listingIds and f.kind <> 'PAST_INSPECTION' order by f.createdAt""")
    List<FileInfo> findInfo(@Param("listingIds") Collection<UUID> listingIds);

    long countByListingIdAndKind(UUID listingId, ListingFileKind kind);

    /** The inspection keeps its photo when the listing no longer shows it. */
    @Modifying
    @Query("""
            update MarketListingFile f set f.kind = 'PAST_INSPECTION'
            where f.listingId = :listingId and f.kind = 'INSPECTION_REPORT'""")
    void retireReports(@Param("listingId") UUID listingId);
}
