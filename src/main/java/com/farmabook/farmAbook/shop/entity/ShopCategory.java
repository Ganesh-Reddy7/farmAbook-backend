package com.farmabook.farmAbook.shop.entity;

import com.farmabook.farmAbook.common.entity.LocalText;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** What shops sell, such as fertilizers. New ones are added in the database. */
@Getter
@NoArgsConstructor
@Entity
@Table(name = "shop_categories")
public class ShopCategory {

    @Id
    private String code;

    @Embedded
    @AttributeOverride(name = "en", column = @Column(name = "name_en"))
    @AttributeOverride(name = "te", column = @Column(name = "name_te"))
    @AttributeOverride(name = "hi", column = @Column(name = "name_hi"))
    private LocalText name;

    /** Needed besides BUSINESS, or null. Such goods always have a printed highest price. */
    private String licenceCode;

    private Boolean hasExpiry;

    /** The registration number and the colour of the label must be told. */
    private Boolean isPoison;

    /** Farmers can ask for a price, so the shop may leave it out. */
    private Boolean byEnquiry;

    private Short position;

    private Boolean isActive;
}
