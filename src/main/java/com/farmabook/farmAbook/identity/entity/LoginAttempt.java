package com.farmabook.farmAbook.identity.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "login_attempts")
public class LoginAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String phone;

    @Column(nullable = false)
    private Integer failedCount = 0;

    private LocalDateTime lockedUntil;

    @Column(nullable = false)
    private LocalDateTime lastAttemptAt;
}