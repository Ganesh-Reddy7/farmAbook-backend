package com.farmabook.farmAbook.tractor.entity;

import com.farmabook.farmAbook.tractor.enums.FuelCheckKind;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** The farmer corrected the estimated diesel in a tank. The estimate goes on from here. */
@Getter
@Setter
@Entity
@Table(name = "tractor_fuel_checks")
public class TractorFuelCheck {

    @Id
    @UuidGenerator
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tractor_id", nullable = false)
    private Tractor tractor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private FuelCheckKind kind;

    /** As entered: what is left, or what was used or lost. */
    @Column(nullable = false, precision = 8, scale = 2)
    private BigDecimal litres;

    @Column(name = "litres_left", nullable = false, precision = 8, scale = 2)
    private BigDecimal litresLeft;

    /** To the estimate, negative when there was less. Null without an estimate. */
    @Column(precision = 8, scale = 2)
    private BigDecimal difference;

    /** Expenses and returns have a day but no time, so this tells which ones of the same day came later. */
    @Column(name = "last_expense_id", nullable = false)
    private long lastExpenseId;

    @Column(name = "last_activity_id", nullable = false)
    private long lastActivityId;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
