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

/** A licence that admins check. Every shop needs BUSINESS, the others only for their categories. */
@Getter
@NoArgsConstructor
@Entity
@Table(name = "shop_licence_types")
public class ShopLicenceType {

    public static final String BUSINESS = "BUSINESS";

    @Id
    private String code;

    @Embedded
    @AttributeOverride(name = "en", column = @Column(name = "name_en"))
    @AttributeOverride(name = "te", column = @Column(name = "name_te"))
    @AttributeOverride(name = "hi", column = @Column(name = "name_hi"))
    private LocalText name;

    private Short position;
}
