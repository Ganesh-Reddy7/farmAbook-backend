package com.farmabook.farmAbook.livestock.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.LocalDateTime;
import java.util.UUID;

/** What one side of a sale says about the other. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "livestock_ratings")
public class LivestockRating {

    @Id
    @UuidGenerator
    private UUID id;

    @Column(nullable = false)
    private UUID requestId;

    @Column(nullable = false)
    private UUID ratedId;

    @Column(nullable = false)
    private Boolean bySeller;

    @Column(nullable = false, length = 150)
    private String raterName;

    @Column(nullable = false)
    private Short stars;

    @Column(length = 500)
    private String comment;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
