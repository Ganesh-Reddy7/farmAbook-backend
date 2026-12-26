package com.farmabook.farmAbook.mandi.repository;

import com.farmabook.farmAbook.mandi.entity.MandiCommodity;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface MandiCommodityRepository extends JpaRepository<MandiCommodity, UUID> {

    @EntityGraph(attributePaths = "crop")
    List<MandiCommodity> findWithCropByIdIn(Collection<UUID> ids);

    interface FarmCrop {
        UUID getCommodityId();
        UUID getCropId();
    }

    /** Crops a farmer can have sown, per commodity. Our crop list has some crops several times. */
    @Query(nativeQuery = true, value = """
            SELECT m.id AS "commodityId", c.id AS "cropId"
            FROM mandi_commodities m JOIN crops named ON named.id = m.crop_id JOIN crops c ON c.crop_name = named.crop_name
            WHERE m.id IN (:ids)
            UNION
            SELECT commodity_id, crop_id FROM mandi_farm_crops WHERE commodity_id IN (:ids)""")
    List<FarmCrop> findFarmCrops(@Param("ids") Collection<UUID> ids);
}
