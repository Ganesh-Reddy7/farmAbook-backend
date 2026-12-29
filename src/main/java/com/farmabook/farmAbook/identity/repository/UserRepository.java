package com.farmabook.farmAbook.identity.repository;

import com.farmabook.farmAbook.identity.entity.User;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByPhone(String phone);
    boolean existsByPhone(String phone);
    boolean existsByEmail(String email);
    Optional<User> findByEmail(String email);

    Optional<User> findByUserId(UUID userId);

    /**
     * The role names of a user who may stay logged in. Empty when the login is over, and one null without a role.
     * Runs with every request, so it reads no whole user.
     */
    @Query("""
            select r.name from User u left join u.userRoles ur left join ur.role r
            where u.userId = :userId and u.isActive = true
              and (u.passwordChangedAt is null or u.passwordChangedAt < :loggedInBefore)
              and not exists (select 1 from EndedLogin e where e.loginId = :loginId)""")
    List<String> rolesIfLoggedIn(UUID userId, UUID loginId, Instant loggedInBefore);
}
