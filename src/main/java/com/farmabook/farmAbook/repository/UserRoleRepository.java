package com.farmabook.farmAbook.repository;

import com.farmabook.farmAbook.entity.User;
import com.farmabook.farmAbook.entity.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserRoleRepository extends JpaRepository<UserRole, UUID> {
    boolean existsByUser_UserIdAndRole_RoleId(
            UUID userId,
            UUID roleId
    );
}