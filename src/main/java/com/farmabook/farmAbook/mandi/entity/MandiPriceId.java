package com.farmabook.farmAbook.mandi.entity;

import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDate;

/** One price per item, market and day. */
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class MandiPriceId implements Serializable {

    private Integer itemNo;
    private Integer marketNo;
    private LocalDate priceDate;
}
