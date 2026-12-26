package com.farmabook.farmAbook.mandi.entity;

import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** What is traded, by the name AGMARKNET uses. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "mandi_commodities")
public class MandiCommodity {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(nullable = false, unique = true, length = 150)
    private String name;

    /** Null when the price is not for the crop as farmers sell it, for example of milled rice. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "crop_id")
    private CropMetaData crop;

    /** More crops of a farm this price is for, besides those named like {@link #crop}. */
    @ManyToMany
    @JoinTable(name = "mandi_farm_crops", joinColumns = @JoinColumn(name = "commodity_id"),
            inverseJoinColumns = @JoinColumn(name = "crop_id"))
    private Set<CropMetaData> farmCrops = new HashSet<>();

    @Column(name = "name_te", length = 150)
    private String nameTe;

    @Column(name = "name_hi", length = 150)
    private String nameHi;
}
