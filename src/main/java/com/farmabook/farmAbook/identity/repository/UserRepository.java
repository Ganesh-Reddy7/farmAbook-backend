package com.farmabook.farmAbook.identity.repository;

import com.farmabook.farmAbook.identity.entity.User;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByPhone(String phone);
    boolean existsByPhone(String phone);
    boolean existsByEmail(String email);
    Optional<User> findByEmail(String email);

    Optional<User> findByUserId(UUID userId);

    /** Runs with every request, so it reads no roles and no whole user. */
    @Query("""
            select count(u) > 0 from User u
            where u.userId = :userId and u.isActive = true
              and (u.passwordChangedAt is null or u.passwordChangedAt < :loggedInBefore)""")
    boolean canStayLoggedIn(UUID userId, Instant loggedInBefore);
}