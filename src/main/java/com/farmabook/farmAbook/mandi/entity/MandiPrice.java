package com.farmabook.farmAbook.mandi.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Prices of one day in one market, in rupees per quintal. Written by {@code PriceImportService}. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "mandi_daily_prices")
@IdClass(MandiPriceId.class)
public class MandiPrice {

    /** Row of mandi_items: the commodity with its variety and grade. */
    @Id
    @Column(name = "item_no", nullable = false)
    private Integer itemNo;

    /** Short number of the market. Only used inside the database, the app gets the UUID of the market. */
    @Id
    @Column(name = "market_no", nullable = false)
    private Integer marketNo;

    @Id
    @Column(name = "price_date", nullable = false)
    private LocalDate priceDate;

    @Column(name = "min_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal minPrice;

    @Column(name = "max_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal maxPrice;

    /** What most of the crop was sold for. */
    @Column(name = "modal_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal modalPrice;
}
