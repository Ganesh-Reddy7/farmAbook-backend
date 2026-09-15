package com.farmabook.farmAbook.repository;

import com.farmabook.farmAbook.entity.LoginAttempt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface LoginAttemptRepository extends JpaRepository<LoginAttempt, Long> {
    Optional<LoginAttempt> findByPhone(String phone);
}
