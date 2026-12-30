package com.farmabook.farmAbook.booking.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

/** Photo of a licence. Deleted as soon as an admin has decided. */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "service_documents")
public class ServiceDocument {

    @Id
    private UUID offeringId;

    @Column(nullable = false)
    private byte[] image;
}
