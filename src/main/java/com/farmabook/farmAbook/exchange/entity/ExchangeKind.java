package com.farmabook.farmAbook.exchange.entity;

import com.farmabook.farmAbook.common.entity.LocalText;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** What can be offered, such as motors and pumps. New ones are added in the database. */
@Getter
@NoArgsConstructor
@Entity
@Table(name = "exchange_kinds")
public class ExchangeKind {

    @Id
    private String code;

    @Embedded
    @AttributeOverride(name = "en", column = @Column(name = "name_en"))
    @AttributeOverride(name = "te", column = @Column(name = "name_te"))
    @AttributeOverride(name = "hi", column = @Column(name = "name_hi"))
    private LocalText name;

    /** Has an RC, which the buyer should check. */
    private Boolean needsPapers;

    private Short position;

    private Boolean isActive;
}
