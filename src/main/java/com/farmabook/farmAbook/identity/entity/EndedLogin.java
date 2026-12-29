package com.farmabook.farmAbook.identity.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

/** A login that was signed out before it expired. */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "ended_logins")
public class EndedLogin {

    @Id
    private UUID loginId;

    @Column(nullable = false)
    private Instant expiresAt;
}
