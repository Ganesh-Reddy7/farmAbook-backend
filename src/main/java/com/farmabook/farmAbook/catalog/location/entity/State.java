package com.farmabook.farmAbook.catalog.location.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.util.UUID;

@Data
@Entity
@Table(name = "states")
public class State {

    @Id
    @GeneratedValue
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "state_code", nullable = false, unique = true, length = 10)
    private String stateCode;

    @Column(name = "state_version")
    private Integer stateVersion;

    @Column(name = "name_en", nullable = false, length = 100)
    private String nameEn;

    @Column(name = "name_local", length = 100)
    private String nameLocal;

    @Column(name = "census_2001_code", length = 10)
    private String census2001Code;

    @Column(name = "census_2011_code", length = 10)
    private String census2011Code;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "state_or_ut", nullable = false, columnDefinition = "char(1)")
    private String stateOrUt; // 'S' or 'U', enforced by DB check constraint states_state_or_ut_check// 'S' or 'U'

    @Column(name = "created_at", insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private OffsetDateTime updatedAt;
}
