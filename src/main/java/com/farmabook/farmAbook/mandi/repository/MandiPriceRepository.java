package com.farmabook.farmAbook.mandi.repository;

import com.farmabook.farmAbook.mandi.entity.MandiPrice;
import com.farmabook.farmAbook.mandi.entity.MandiPriceId;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Every market reports on its own days, so "latest" is the last report of each market since a day. */
public interface MandiPriceRepository extends JpaRepository<MandiPrice, MandiPriceId> {

    /**
     * Call first, in the same transaction as the queries below. Their filters are optional, and after a few calls
     * Postgres would reuse one plan for all of them, which takes seconds instead of milliseconds for all of India.
     */
    @Query(nativeQuery = true, value = "SELECT set_config('plan_cache_mode', 'force_custom_plan', true)")
    String planEachQuery();

    @Query("select max(p.priceDate) from MandiPrice p")
    Optional<LocalDate> findLastDate();

    @Query("select min(p.priceDate) from MandiPrice p")
    LocalDate findFirstDate();

    interface CommodityFigures {
        UUID getCommodityId();
        long getMarkets();
        BigDecimal getLowest();
        BigDecimal getAverage();
        BigDecimal getHighest();
        /** Average difference to the price before, in the markets that have one. */
        BigDecimal getChange();
        /** Average price before in the same markets. */
        BigDecimal getPrevious();
        long getCompared();
        LocalDate getLastDate();
    }

    /** The price before is the last report of the same market that is at least so many days older. */
    @Query(nativeQuery = true, value = """
            SELECT latest.commodity_id AS "commodityId", count(DISTINCT latest.market_no) AS "markets",
                   min(latest.modal_price) AS "lowest", avg(latest.modal_price) AS "average",
                   max(latest.modal_price) AS "highest", avg(latest.modal_price - before.modal_price) AS "change",
                   avg(before.modal_price) AS "previous",
                   count(DISTINCT latest.market_no) FILTER (WHERE before.modal_price IS NOT NULL) AS "compared",
                   max(latest.price_date) AS "lastDate"
            FROM (SELECT DISTINCT ON (p.item_no, p.market_no) p.*, i.commodity_id
                  FROM mandi_daily_prices p JOIN mandi_items i ON i.item_no = p.item_no
                       JOIN mandi_markets m ON m.market_no = p.market_no
                  WHERE p.price_date >= :since
                    AND (CAST(:commodityId AS uuid) IS NULL OR i.commodity_id = CAST(:commodityId AS uuid))
                    AND (CAST(:stateId AS uuid) IS NULL OR m.state_id = CAST(:stateId AS uuid))
                    AND (CAST(:districtId AS uuid) IS NULL OR m.district_id = CAST(:districtId AS uuid))
                  ORDER BY p.item_no, p.market_no, p.price_date DESC) latest
                 LEFT JOIN LATERAL (
                  SELECT o.modal_price FROM mandi_daily_prices o
                  WHERE o.item_no = latest.item_no AND o.market_no = latest.market_no
                    AND o.price_date <= latest.price_date - CAST(:days AS integer) AND o.price_date >= :compareSince
                  ORDER BY o.price_date DESC LIMIT 1) before ON true
            GROUP BY latest.commodity_id""")
    List<CommodityFigures> findFigures(@Param("commodityId") UUID commodityId, @Param("stateId") UUID stateId,
                                       @Param("districtId") UUID districtId, @Param("since") LocalDate since,
                                       @Param("compareSince") LocalDate compareSince, @Param("days") int days);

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
            FROM (SELECT p.*, i.variety, i.grade, m.id AS market_id, m.name AS market, m.district_name, s.name_en AS state,
                         row_number() OVER report AS age, lead(p.modal_price) OVER report AS previous
                  FROM mandi_daily_prices p JOIN mandi_items i ON i.item_no = p.item_no
                       JOIN mandi_markets m ON m.market_no = p.market_no JOIN states s ON s.id = m.state_id
                  WHERE p.price_date >= :compareSince AND i.commodity_id = :commodityId
                    AND (CAST(:stateId AS uuid) IS NULL OR m.state_id = CAST(:stateId AS uuid))
                    AND (CAST(:districtId AS uuid) IS NULL OR m.district_id = CAST(:districtId AS uuid))
                  WINDOW report AS (PARTITION BY p.item_no, p.market_no ORDER BY p.price_date DESC)) latest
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
            FROM mandi_daily_prices p JOIN mandi_items i ON i.item_no = p.item_no
                 JOIN mandi_markets m ON m.market_no = p.market_no
            WHERE i.commodity_id = :commodityId AND p.price_date >= :since
              AND (CAST(:marketId AS uuid) IS NULL OR m.id = CAST(:marketId AS uuid))
              AND (CAST(:stateId AS uuid) IS NULL OR m.state_id = CAST(:stateId AS uuid))
              AND (CAST(:districtId AS uuid) IS NULL OR m.district_id = CAST(:districtId AS uuid))
              AND (CAST(:variety AS varchar) IS NULL OR i.variety = CAST(:variety AS varchar))
              AND (CAST(:grade AS varchar) IS NULL OR i.grade = CAST(:grade AS varchar))
            GROUP BY p.price_date
            ORDER BY p.price_date""")
    List<DayPrice> findTrend(@Param("commodityId") UUID commodityId, @Param("marketId") UUID marketId,
                             @Param("stateId") UUID stateId, @Param("districtId") UUID districtId,
                             @Param("variety") String variety, @Param("grade") String grade,
                             @Param("since") LocalDate since);

    interface CropFigures {
        long getSamples();
        BigDecimal getLow();
        BigDecimal getMiddle();
        BigDecimal getHigh();
    }

    @Query(nativeQuery = true, value = """
            SELECT count(DISTINCT market_no) AS "samples", min(modal_price) AS "low", max(modal_price) AS "high",
                   CAST(percentile_cont(0.5) WITHIN GROUP (ORDER BY modal_price) AS numeric) AS "middle"
            FROM (SELECT DISTINCT ON (p.item_no, p.market_no) p.market_no, p.modal_price
                  FROM mandi_daily_prices p
                  JOIN mandi_items i ON i.item_no = p.item_no
                  JOIN mandi_commodities c ON c.id = i.commodity_id
                  JOIN mandi_markets m ON m.market_no = p.market_no
                  WHERE c.crop_id = :cropId AND p.price_date >= :since
                    AND (CAST(:stateId AS uuid) IS NULL OR m.state_id = CAST(:stateId AS uuid))
                  ORDER BY p.item_no, p.market_no, p.price_date DESC) latest""")
    CropFigures findCropFigures(@Param("cropId") UUID cropId, @Param("stateId") UUID stateId,
                                @Param("since") LocalDate since);
}
