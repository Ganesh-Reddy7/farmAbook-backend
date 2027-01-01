package com.farmabook.farmAbook.storage.entity;

import com.farmabook.farmAbook.common.entity.LocalText;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** A kind of storage, such as cold storages. New ones are added in the database. */
@Getter
@NoArgsConstructor
@Entity
@Table(name = "storage_types")
public class StorageType {

    @Id
    private String code;

    @Embedded
    @AttributeOverride(name = "en", column = @Column(name = "name_en"))
    @AttributeOverride(name = "te", column = @Column(name = "name_te"))
    @AttributeOverride(name = "hi", column = @Column(name = "name_hi"))
    private LocalText name;

    @Embedded
    @AttributeOverride(name = "en", column = @Column(name = "about_en"))
    @AttributeOverride(name = "te", column = @Column(name = "about_te"))
    @AttributeOverride(name = "hi", column = @Column(name = "about_hi"))
    private LocalText about;

    /** What an admin checks. */
    @Embedded
    @AttributeOverride(name = "en", column = @Column(name = "licence_en"))
    @AttributeOverride(name = "te", column = @Column(name = "licence_te"))
    @AttributeOverride(name = "hi", column = @Column(name = "licence_hi"))
    private LocalText licence;

    /** Has a temperature. */
    private Boolean isCooled;

    private Short position;

    private Boolean isActive;
}
