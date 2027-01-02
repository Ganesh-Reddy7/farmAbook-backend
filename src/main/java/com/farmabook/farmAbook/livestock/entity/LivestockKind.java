package com.farmabook.farmAbook.livestock.entity;

import com.farmabook.farmAbook.common.entity.LocalText;
import com.farmabook.farmAbook.livestock.enums.Sex;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** What can be sold, such as cows. New ones are added in the database. */
@Getter
@NoArgsConstructor
@Entity
@Table(name = "livestock_kinds")
public class LivestockKind {

    @Id
    private String code;

    @Embedded
    @AttributeOverride(name = "en", column = @Column(name = "name_en"))
    @AttributeOverride(name = "te", column = @Column(name = "name_te"))
    @AttributeOverride(name = "hi", column = @Column(name = "name_hi"))
    private LocalText name;

    /** A cow is always female. Null when it can be both. */
    @Enumerated(EnumType.STRING)
    private Sex fixedSex;

    private Boolean givesMilk;

    /** Ploughing and carts. */
    private Boolean doesWork;

    private Boolean isPoultry;

    private Boolean hasTag;

    /** Only to be sold for farming, dairy and rearing. */
    private Boolean rearingOnly;

    private Short position;

    private Boolean isActive;
}
