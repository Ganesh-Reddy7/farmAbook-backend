package com.farmabook.farmAbook.livestock.entity;

import com.farmabook.farmAbook.livestock.enums.RequestSide;
import com.farmabook.farmAbook.livestock.enums.RequestStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** A buyer and a seller about one animal. Names, phones and the amount stay as they were when it was made. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "livestock_requests")
public class LivestockRequest {

    @Id
    @UuidGenerator
    private UUID id;

    @Column(nullable = false, updatable = false)
    private Long requestNo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "animal_id", nullable = false)
    private LivestockAnimal animal;

    /** When it answers somebody who wants such an animal. */
    private UUID wantedId;

    /** The seller offered it, so the buyer answers. */
    @Column(nullable = false)
    private Boolean bySeller;

    @Column(nullable = false, updatable = false)
    private UUID buyerId;

    @Column(nullable = false, length = 150)
    private String buyerName;

    @Column(nullable = false, length = 20)
    private String buyerPhone;

    @Column(nullable = false, length = 20)
    private String sellerPhone;

    @Column(nullable = false)
    private Integer quantity;

    /** For all of them together. */
    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(precision = 14, scale = 2)
    private BigDecimal finalAmount;

    @Column(length = 500)
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 9)
    private RequestStatus status = RequestStatus.REQUESTED;

    @Column(length = 300)
    private String reasonNote;

    @Column(nullable = false)
    private LocalDateTime answerBy;

    private LocalDateTime acceptedAt;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    /** Who has to accept or decline it. */
    public RequestSide answeredBy() {
        return bySeller ? RequestSide.BUYER : RequestSide.SELLER;
    }
}
