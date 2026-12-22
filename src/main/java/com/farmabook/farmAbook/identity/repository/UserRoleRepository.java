package com.farmabook.farmAbook.identity.repository;

import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.identity.entity.UserRole;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserRoleRepository extends JpaRepository<UserRole, UUID> {
    boolean existsByUser_UserIdAndRole_RoleId(
            UUID userId,
            UUID roleId
    );
}