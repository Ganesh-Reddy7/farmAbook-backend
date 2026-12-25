package com.farmabook.farmAbook.mandi.repository;

import com.farmabook.farmAbook.mandi.entity.MandiPrice;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Every market reports on its own days, so "latest" is the last report of each market since a day. */
public interface MandiPriceRepository extends JpaRepository<MandiPrice, UUID> {

    @Query("select max(p.priceDate) from MandiPrice p")
    Optional<LocalDate> findLastDate();

    interface CommodityFigures {
        UUID getCommodityId();
        long getMarkets();
        BigDecimal getLowest();
        BigDecimal getAverage();
        BigDecimal getHighest();
        /** Average difference to the report before, in the markets that have one. */
        BigDecimal getChange();
        LocalDate getLastDate();
    }

    @Query(nativeQuery = true, value = """
            SELECT commodity_id AS "commodityId", count(DISTINCT market_id) AS "markets",
                   min(modal_price) AS "lowest", avg(modal_price) AS "average", max(modal_price) AS "highest",
                   avg(modal_price - previous) AS "change", max(price_date) AS "lastDate"
            FROM (SELECT p.*,
                         row_number() OVER report AS age, lead(p.modal_price) OVER report AS previous
                  FROM mandi_prices p JOIN mandi_markets m ON m.id = p.market_id
                  WHERE p.price_date >= :compareSince
                    AND (CAST(:commodityId AS uuid) IS NULL OR p.commodity_id = CAST(:commodityId AS uuid))
                    AND (CAST(:stateId AS uuid) IS NULL OR m.state_id = CAST(:stateId AS uuid))
                    AND (CAST(:districtId AS uuid) IS NULL OR m.district_id = CAST(:districtId AS uuid))
                  WINDOW report AS (PARTITION BY p.commodity_id, p.market_id, p.variety, p.grade
                                    ORDER BY p.price_date DESC)) latest
            WHERE age = 1 AND price_date >= :since
            GROUP BY commodity_id""")
    List<CommodityFigures> findFigures(@Param("commodityId") UUID commodityId, @Param("stateId") UUID stateId,
                                       @Param("districtId") UUID districtId, @Param("since") LocalDate since,
                                       @Param("compareSince") LocalDate compareSince);

    interface MarketPrice {
        UUID getMarketId();
        String getMarket();
        String getDistrict();
        String getState();
        String getVariety();
        String getGrade();
        LocalDate getPriceDate();
        BigDecimal getLow();
        BigDecimal getModal();
        BigDecimal getHigh();
        BigDecimal getPrevious();
    }

    @Query(nativeQuery = true, value = """
            SELECT market_id AS "marketId", market AS "market", district_name AS "district", state AS "state",
                   variety AS "variety", grade AS "grade", price_date AS "priceDate", min_price AS "low",
                   modal_price AS "modal", max_price AS "high", previous AS "previous"
            FROM (SELECT p.*, m.name AS market, m.district_name, s.name_en AS state,
                         row_number() OVER report AS age, lead(p.modal_price) OVER report AS previous
                  FROM mandi_prices p JOIN mandi_markets m ON m.id = p.market_id JOIN states s ON s.id = m.state_id
                  WHERE p.price_date >= :compareSince AND p.commodity_id = :commodityId
                    AND (CAST(:stateId AS uuid) IS NULL OR m.state_id = CAST(:stateId AS uuid))
                    AND (CAST(:districtId AS uuid) IS NULL OR m.district_id = CAST(:districtId AS uuid))
                  WINDOW report AS (PARTITION BY p.market_id, p.variety, p.grade ORDER BY p.price_date DESC)) latest
            WHERE age = 1 AND price_date >= :since
            ORDER BY modal_price DESC, market, variety, grade
            LIMIT 500""")
    List<MarketPrice> findMarketPrices(@Param("commodityId") UUID commodityId, @Param("stateId") UUID stateId,
                                       @Param("districtId") UUID districtId, @Param("since") LocalDate since,
                                       @Param("compareSince") LocalDate compareSince);

    interface DayPrice {
        LocalDate getDay();
        BigDecimal getLow();
        BigDecimal getAverage();
        BigDecimal getHigh();
    }

    @Query(nativeQuery = true, value = """
            SELECT p.price_date AS "day", min(p.min_price) AS "low", avg(p.modal_price) AS "average",
                   max(p.max_price) AS "high"
            FROM mandi_prices p JOIN mandi_markets m ON m.id = p.market_id
            WHERE p.commodity_id = :commodityId AND p.price_date >= :since
              AND (CAST(:marketId AS uuid) IS NULL OR m.id = CAST(:marketId AS uuid))
              AND (CAST(:stateId AS uuid) IS NULL OR m.state_id = CAST(:stateId AS uuid))
              AND (CAST(:districtId AS uuid) IS NULL OR m.district_id = CAST(:districtId AS uuid))
            GROUP BY p.price_date
            ORDER BY p.price_date""")
    List<DayPrice> findTrend(@Param("commodityId") UUID commodityId, @Param("marketId") UUID marketId,
                             @Param("stateId") UUID stateId, @Param("districtId") UUID districtId,
                             @Param("since") LocalDate since);

    interface CropFigures {
        long getSamples();
        BigDecimal getLow();
        BigDecimal getMiddle();
        BigDecimal getHigh();
    }

    @Query(nativeQuery = true, value = """
            SELECT count(DISTINCT market_id) AS "samples", min(modal_price) AS "low", max(modal_price) AS "high",
                   CAST(percentile_cont(0.5) WITHIN GROUP (ORDER BY modal_price) AS numeric) AS "middle"
            FROM (SELECT DISTINCT ON (p.commodity_id, p.market_id, p.variety, p.grade) p.market_id, p.modal_price
                  FROM mandi_prices p
                  JOIN mandi_commodities c ON c.id = p.commodity_id
                  JOIN mandi_markets m ON m.id = p.market_id
                  WHERE c.crop_id = :cropId AND p.price_date >= :since
                    AND (CAST(:stateId AS uuid) IS NULL OR m.state_id = CAST(:stateId AS uuid))
                  ORDER BY p.commodity_id, p.market_id, p.variety, p.grade, p.price_date DESC) latest""")
    CropFigures findCropFigures(@Param("cropId") UUID cropId, @Param("stateId") UUID stateId,
                                @Param("since") LocalDate since);
}
