package com.farmabook.farmAbook.identity.repository;

import com.farmabook.farmAbook.identity.entity.LoginAttempt;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface LoginAttemptRepository extends JpaRepository<LoginAttempt, Long> {
    Optional<LoginAttempt> findByPhone(String phone);
}
