package com.farmabook.farmAbook.identity.repository;

import com.farmabook.farmAbook.identity.entity.EndedLogin;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.UUID;

public interface EndedLoginRepository extends JpaRepository<EndedLogin, UUID> {

    @Modifying
    @Query("delete from EndedLogin e where e.expiresAt < :now")
    void deleteExpired(Instant now);
}
