package com.farmabook.farmAbook.booking.entity;

import com.farmabook.farmAbook.common.entity.LocalText;
import com.farmabook.farmAbook.booking.enums.PriceUnit;
import com.farmabook.farmAbook.booking.enums.WeatherRule;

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

/** One kind of work of a service, with its own price. */
@Getter
@NoArgsConstructor
@Entity
@Table(name = "service_works")
public class ServiceWork {

    @Id
    private String code;

    private String typeCode;

    @Embedded
    @AttributeOverride(name = "en", column = @Column(name = "name_en"))
    @AttributeOverride(name = "te", column = @Column(name = "name_te"))
    @AttributeOverride(name = "hi", column = @Column(name = "name_hi"))
    private LocalText name;

    @Enumerated(EnumType.STRING)
    private PriceUnit unit;

    /** Null when the weather does not matter. */
    @Enumerated(EnumType.STRING)
    private WeatherRule weatherRule;

    private Short position;

    private Boolean isActive;
}
