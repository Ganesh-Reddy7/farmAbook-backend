package com.farmabook.farmAbook.livestock.entity;

import com.farmabook.farmAbook.common.entity.LocalText;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** New ones are added in the database. */
@Getter
@NoArgsConstructor
@Entity
@Table(name = "livestock_breeds")
public class LivestockBreed {

    @Id
    private String code;

    private String kindCode;

    @Embedded
    @AttributeOverride(name = "en", column = @Column(name = "name_en"))
    @AttributeOverride(name = "te", column = @Column(name = "name_te"))
    @AttributeOverride(name = "hi", column = @Column(name = "name_hi"))
    private LocalText name;

    private Short position;

    private Boolean isActive;
}
