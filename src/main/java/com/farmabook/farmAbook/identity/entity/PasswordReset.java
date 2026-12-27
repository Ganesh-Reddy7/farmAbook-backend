package com.farmabook.farmAbook.identity.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/** The newest one-time code of a user for a new password. */
@Getter
@Setter
@Entity
@Table(name = "password_resets")
public class PasswordReset {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    /** Null once it was used. */
    private String codeHash;

    @Column(nullable = false)
    private Instant expiresAt;

    /** How often a code was tried. */
    @Column(nullable = false)
    private int attempts;

    /** Read out by an admin instead of sent by email. */
    @Column(nullable = false)
    private boolean byAdmin;

    /** Last email, and how many there were since dayStart. */
    private Instant sentAt;
    private Instant dayStart;

    @Column(nullable = false)
    private int dayCount;
}
