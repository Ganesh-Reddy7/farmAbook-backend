package com.farmabook.farmAbook.identity.repository;

import com.farmabook.farmAbook.identity.entity.PasswordReset;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;
import java.util.UUID;

public interface PasswordResetRepository extends JpaRepository<PasswordReset, UUID> {

    /** Locked, so that codes cannot be tried at the same time to get more attempts. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PasswordReset> findByUserId(UUID userId);
}
